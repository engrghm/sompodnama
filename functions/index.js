// টাকার খাতা: Google Play-তে কেনা প্যাকেজ যাচাই করে নিজে থেকে চালু করে।
// অ্যাপ playBuys/<token> ডক লেখে → এই ফাংশন Google Play Developer API দিয়ে কেনাটা আসল কিনা দেখে
// → ent/<uid>-এ প্যাকেজ বসায় আর ডকটা "approved" করে। বসানোর নিয়ম PLAY-STORE.md-এ।
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { google } = require("googleapis");

initializeApp();
const PACKAGE = "com.sompodnama.takarkhata";
const DAYS = { life: 0, y10: 3653, y1: 365, m3: 91 };

exports.verifyPlayBuy = onDocumentCreated({ document: "playBuys/{id}", region: "asia-south1" }, async (event) => {
  const snap = event.data; if (!snap) return;
  const d = snap.data();
  const plan = String(d.plan || ""), productId = "takar_" + plan;
  if (!(plan in DAYS) || d.productId !== productId || !d.token || !d.uid) {
    await snap.ref.update({ status: "rejected", reason: "bad request", doneAt: FieldValue.serverTimestamp() });
    return;
  }
  const db = getFirestore();
  // the same Play purchase can only ever be used once
  const used = db.doc("playTokens/" + Buffer.from(d.token).toString("base64url").slice(0, 1400));
  try {
    const auth = new google.auth.GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] });
    const api = google.androidpublisher({ version: "v3", auth });
    const res = await api.purchases.products.get({ packageName: PACKAGE, productId, token: d.token });
    if (res.data.purchaseState !== 0) {
      await snap.ref.update({ status: "rejected", reason: "purchaseState " + res.data.purchaseState, doneAt: FieldValue.serverTimestamp() });
      return;
    }
    await db.runTransaction(async (tx) => {
      if ((await tx.get(used)).exists) throw new Error("token already used");
      const entRef = db.doc("ent/" + d.uid), ent = await tx.get(entRef), cur = ent.exists ? ent.data() : {};
      const upd = { plan, source: "play", updatedAt: FieldValue.serverTimestamp(), lastReq: snap.id };
      if (DAYS[plan] === 0) upd.life = true;
      else {
        const prev = cur.until && cur.until.toMillis ? cur.until.toMillis() : 0;
        upd.until = Timestamp.fromMillis(Math.max(Date.now(), prev) + DAYS[plan] * 864e5);
      }
      tx.set(entRef, upd, { merge: true });
      tx.set(used, { uid: d.uid, at: FieldValue.serverTimestamp(), orderId: res.data.orderId || "" });
      tx.update(snap.ref, { status: "approved", orderId: res.data.orderId || "", doneAt: FieldValue.serverTimestamp() });
    });
  } catch (e) {
    // leave it pending so the admin can still approve it by hand from the app
    await snap.ref.update({ verifyError: String((e && e.message) || e).slice(0, 300) });
  }
});
