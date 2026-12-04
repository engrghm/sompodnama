# টাকার খাতা Play Store-এ তোলা: ধাপে ধাপে

অ্যাপের দিকের কাজ তৈরি:
- Android 16 (API 36) টার্গেট করা হয়েছে, Capacitor 8-এ তোলা হয়েছে।
- GitHub Actions থেকে সাইন করা `.aab` ফাইল বানানো হয়।
- অ্যাপের ভেতরে অ্যাকাউন্ট মোছার ব্যবস্থা আছে।
- প্রাইভেসি পলিসি, শর্তাবলি (`terms.html`) আর ডেটা মোছার পাতা তৈরি। অ্যাকাউন্ট খোলার পাতায় শর্তাবলি আর প্রাইভেসি পলিসির লিংক আছে।
- স্টোরের লেখা, আইকন, ফিচার গ্রাফিক আর স্ক্রিনশট `play-store/` ফোল্ডারে আছে।

নিচের কাজগুলো আপনাকে নিজে করতে হবে। এগুলোতে আপনার পরিচয়, টাকা আর গুগল অ্যাকাউন্ট লাগে।

---

## ধাপ ১: ডেভেলপার অ্যাকাউন্ট খোলা
1. https://play.google.com/console যান, যে গুগল অ্যাকাউন্টে অ্যাপ রাখবেন সেটা দিয়ে ঢুকুন।
2. **Personal** অ্যাকাউন্ট বেছে নিন, এককালীন ২৫ ডলার ফি দিন।
3. পরিচয় যাচাই করুন: জাতীয় পরিচয়পত্র বা পাসপোর্ট, ঠিকানা আর ফোন নম্বর লাগবে। যাচাই হতে কয়েক দিন লাগতে পারে।

> **জরুরি:** নতুন ব্যক্তিগত অ্যাকাউন্টে সরাসরি সবার জন্য (Production) ছাড়া যায় না। আগে **Closed testing**-এ অন্তত **১২ জন টেস্টার** টানা **১৪ দিন** অ্যাপটা রাখতে হয়। তারপরই Production-এর জন্য আবেদন করা যায় (ধাপ ৭)। তাই এখন থেকেই ১২ জন বন্ধু বা আত্মীয়ের জিমেইল ঠিকানা জোগাড় করে রাখুন।

## ধাপ ২: অ্যাপ তৈরি
**Create app**-এ এগুলো দিন:
- App name: `টাকার খাতা: আয়-ব্যয় ও সম্পদ`
- Default language: **Bengali – bn-BD**
- App or game: **App**
- Free or paid: **Free**
- দুটো ঘোষণায় টিক দিন।

## ধাপ ৩: App content (বাঁ দিকে Policy → App content)
| বিষয় | কী দেবেন |
|---|---|
| Privacy policy | `https://engrghm.github.io/sompodnama/privacy.html` |
| App access | **All or some functionality is restricted** → নির্দেশনা: "Tap গুগল দিয়ে চালিয়ে যান on the start screen and sign in with any Google account. A new Google account gets every feature free for 30 days, no payment needed. Email/password accounts can only view records." কোনো আসল পাসওয়ার্ড দেবেন না। |
| Ads | **No, my app does not contain ads** |
| Content rating | প্রশ্নমালা পূরণ করুন। ক্যাটাগরি **All other app types**। সহিংসতা, জুয়া, ইউজারদের মধ্যে চ্যাট: সব **No**। |
| Target audience | **18 and over** |
| Data safety | নিচের "ডেটা সেফটির উত্তর" অংশ দেখুন |
| Account deletion | মোছার পাতার লিংক: `https://engrghm.github.io/sompodnama/delete-account.html` |
| Financial features | অ্যাপ টাকা রাখে না, পাঠায় না, ধার দেয় না, কয়েন কেনাবেচাও করে না, শুধু নিজের হিসাব রাখে। তালিকায় ব্যক্তিগত বাজেট বা হিসাব রাখার মতো কোনো অপশন থাকলে সেটা বেছে নিন, না থাকলে "my app doesn't provide any financial features" দিন। |
| Government app, News, Health | **No** |

### ডেটা সেফটির উত্তর
- **Does your app collect or share user data?** Yes। গুগল লগইনের হিসাব Firebase-এ যায়, তাই।
- **Is all data encrypted in transit?** Yes
- **Do you provide a way to request deletion?** Yes, অ্যাপের ভেতরে আর ওয়েব পাতায়।
- **কোন ধরনের ডেটা Collected** (কোনোটাই *Shared* নয়, বিক্রি হয় না):

| Data type | Collected | Optional? | কেন (Purpose) |
|---|---|---|---|
| Personal info → **Name** | Yes | Required | App functionality, Account management |
| Personal info → **Email address** | Yes | Required | App functionality, Account management |
| Financial info → **Other financial info** | Yes | Required | App functionality |
| Financial info → **Purchase history** | Yes | Required | App functionality (কোন প্যাকেজ কবে কেনা) |
| Photos and videos → **Photos** | Yes | Optional | App functionality (রসিদের ছবি) |

- লোকেশন, কন্টাক্ট, অ্যাপ ব্যবহারের তথ্য (analytics), ডিভাইস আইডি: **কোনোটাই নয়**।
- এআই সহকারীতে ব্যবহারকারী নিজের জেমিনি চাবি বসালে তবেই হিসাবের সারাংশ গুগল জেমিনিতে যায়। এটা ব্যবহারকারীর নিজের চালু করা কাজ, তাই সাধারণত "sharing" ধরা হয় না, প্রাইভেসি পলিসিতে লেখা আছে। Play যদি এটা নিয়ে প্রশ্ন তোলে, Financial info-র জন্য Shared → Yes দিয়ে কারণে লিখুন "user-initiated AI assistant with the user's own key"।

## ধাপ ৪: স্টোরের পাতা
**Grow users → Store presence → Main store listing**। কী কোথায় বসাতে হবে, তা [play-store/listing.md](play-store/listing.md)-এ লেখা আছে: নাম, ছোট ও বড় বর্ণনা, আইকন, ফিচার গ্রাফিক, ৬টা স্ক্রিনশট, Category **Finance**, যোগাযোগের ইমেইল।

## ধাপ ৫: প্রথম `.aab` ফাইল আপলোড (Closed testing)
1. `main`-এ পুশ হলে GitHub-এর **Actions → Android APK** নিজে থেকে চলবে। শেষ হলে **Releases**-এ `takar-khata-1.0.N.aab` পাবেন। Actions-এর রানের নিচে `takar-khata-play-bundle` নামেও থাকে।
2. Play Console → **Test and release → Testing → Closed testing → Create track** (বা আগে থেকে থাকা "Alpha") → **Create new release**।
3. **Play App Signing** জিজ্ঞেস করলে **Use Google-generated key** (ডিফল্ট) রাখুন। আমাদের নিজের কী তখন "upload key" হয়ে যায়। এই কী `android-app/signing/`-এ আছে আর GitHub Secrets-এ রাখা আছে। কখনো হারাবেন না, কাউকে দেবেন না।
4. `.aab` ফাইল আপলোড করুন, Release notes-এ লিখুন যেমন "প্রথম সংস্করণ"।
5. **Testers** ট্যাবে একটা ইমেইল লিস্ট বানিয়ে ১২+ জনের জিমেইল দিন। নিচের **opt-in link** তাদের পাঠান। লিংক খুলে "Become a tester" চাপলে তারা Play Store থেকে ইনস্টল করতে পারবে।
6. **Send for review**। প্রথম রিভিউতে সাধারণত কয়েক দিন লাগে।

## ধাপ ৬: গুগল লগইন যেন Play-র অ্যাপে কাজ করে (খুব জরুরি)
Play নিজের কী দিয়ে অ্যাপ আবার সাইন করে, তাই ওই কীর SHA-1 Firebase-এ না দিলে Play থেকে নামানো অ্যাপে "গুগল দিয়ে চালিয়ে যান" কাজ করবে না।
1. Play Console → **Test and release → Setup → App signing** → **App signing key certificate**-এর **SHA-1** আর **SHA-256** কপি করুন।
2. Firebase Console → Project settings → Your apps → Android অ্যাপ (`com.sompodnama.takarkhata`) → **Add fingerprint** → দুটোই যোগ করুন।
3. ওই পাতা থেকে নতুন **google-services.json** নামিয়ে `android-app/android/app/` ফোল্ডারে আগেরটার জায়গায় রাখুন, আর Claude-কে বলুন। Claude নতুন বিল্ড বানাবে।
4. পুরোনো SHA-1 (`E6:6B:69:...:EE:46`) মুছবেন না, GitHub থেকে নামানো APK-র জন্য ওটা লাগবে।

## ধাপ ৭: Production-এ ছাড়া
- টেস্টাররা টানা ১৪ দিন অ্যাপ রাখার পর **Dashboard → Apply for production** চালু হবে। কয়েকটা প্রশ্নের উত্তর দিন: টেস্টাররা কী বলেছে, কী ঠিক করেছেন।
- অনুমতি পেলে **Production → Create new release**। একই বা নতুন `.aab` দিন → **Countries**-এ বাংলাদেশ আর যেসব দেশ চান → Review।

## ধাপ ৮: প্যাকেজ আর ফ্রি ট্রায়াল চালু করা
অ্যাপে কোড তৈরি: গুগল অ্যাকাউন্টে প্রথম লগইনে ৩০ দিনের ট্রায়াল, তারপর প্যাকেজ না থাকলে শুধু দেখা যায়। নিচের কাজগুলো না করা পর্যন্ত কারও অ্যাপ লক হবে না, সবাই আগের মতো সব ব্যবহার করতে পারবে। ইমেইল ও পাসওয়ার্ডের অ্যাকাউন্ট সব কাজ শেষ হলেও খোলা থাকবে, যতক্ষণ না আপনি Claude-কে বলেন "ইমেইল অ্যাকাউন্টেও লক চালু করুন"।

1. **Firestore নিয়ম:** Firebase Console → Firestore Database → **Rules**-এ রিপোর [firestore.rules](firestore.rules)-এর পুরো লেখা বসিয়ে **Publish**।
2. **ইমেইল ও মোবাইল নম্বরের লগইন চালু করুন:** Firebase Console → **Authentication → Sign-in method → Add new provider → Email/Password** → **Enable** → Save। ("Email link" চালু করার দরকার নেই।) মোবাইল নম্বরের অ্যাকাউন্টও এটা দিয়েই চলে, SMS লাগে না। এটা চালু না করা পর্যন্ত নতুন ইমেইল বা নম্বরের অ্যাকাউন্ট আগের মতো শুধু ফোনে খোলে।
   - **পাসওয়ার্ড রিসেটের ইমেইল:** Authentication → **Templates → Password reset**-এ চাইলে ভাষা বাংলা আর প্রেরকের নাম "টাকার খাতা" করে দিন।
   - **নম্বরের পাসওয়ার্ড ভুলে গেলে:** রিসেট লিংক যায় না। Authentication → Users-এ নম্বরটা `p8801XXXXXXXXX@phone…` রূপে দেখবেন। ব্যবহারকারী ব্যাকআপ রাখলে সেই অ্যাকাউন্ট মুছে দিন, তিনি নতুন করে খুলে ব্যাকআপ ফিরিয়ে আনবেন।
3. **নিজেকে অ্যাডমিন করুন:** অ্যাপে গুগল দিয়ে লগইন করুন। Firebase Console → **Authentication → Users**-এ আপনার ইমেইলের পাশের **User UID** কপি করুন। Firestore Database → **Start collection** → নাম `config` → Document ID `admins` → field `uids`, ধরন **array**, তার ভেতরে আপনার UID (string)। এরপর অ্যাপের প্রোফাইল → **প্যাকেজ ও পেমেন্ট**-এ বিকাশ/নগদের অপেক্ষমাণ অনুরোধ দেখবেন, "চালু করুন" চাপলে সেই ব্যবহারকারীর প্যাকেজ চালু হবে।
4. **বিকাশ ও নগদ নম্বর:** `index.html`-এ `PAY_VIA`-তে বসানো আছে (বিকাশ 01713623276, নগদ 01813623276)। বদলাতে চাইলে Claude-কে বলুন। ওয়েবসাইট আর অ্যান্ড্রয়েড অ্যাপ, দুই জায়গাতেই বিকাশ/নগদের ঘর দেখায়।
5. **হাতে প্যাকেজ চালু:** প্রোফাইল → **প্যাকেজ ও পেমেন্ট**-এ অ্যাডমিন হিসেবে দুটো জিনিস দেখবেন:
   - **নিজে প্যাকেজ চালু করুন:** ব্যবহারকারীর ইমেইল আর প্যাকেজ বেছে চালু করুন (ক্যাশ, আলাদা করে বিকাশ/নগদ, উপহার যাই হোক)। শর্ত একটাই: সেই ব্যবহারকারী অন্তত একবার গুগল দিয়ে লগইন করেছেন। আগের মেয়াদ থাকলে নতুন মেয়াদ তার সাথে যোগ হয়।
   - **অপেক্ষমাণ পেমেন্ট:** ব্যবহারকারী বিকাশ/নগদের TrxID দিয়ে যে অনুরোধ পাঠায়। আপনার বিকাশ/নগদে টাকা এসেছে কিনা মিলিয়ে "চালু করুন" বা "বাতিল" চাপুন।

### পরে Google Play-তে দিলে (এখন লাগবে না)
এখন Google Play Billing বন্ধ (`index.html`-এ `PLAY_BILLING = false`)। গুগলের নিয়মে Play Store-এর অ্যাপে ডিজিটাল ফিচারের টাকা বিকাশ/নগদে নেওয়া যায় না, তাই অ্যাপ Play-তে দেওয়ার আগে Claude-কে বলুন "Play Billing চালু করুন"। তখন অ্যাপে বিকাশ/নগদের ঘরের বদলে "Google Play দিয়ে কিনুন" আসবে, আর এগুলো করতে হবে:

1. **Play Console-এ প্যাকেজ বানান:** আগে **Settings → Payments profile** খুলে মার্চেন্ট অ্যাকাউন্ট চালু করুন। তারপর **Monetize with Play → Products → In-app products → Create product**, এই চারটা (ID হুবহু এমন):

   | Product ID | নাম | দাম |
   |---|---|---|
   | `takar_life` | ওয়ান টাইম (আজীবন) | ৳১,৯৯০ |
   | `takar_y10` | ১০ বছর | ৳১,৪৯০ |
   | `takar_y1` | ১ বছর | ৳২৯০ |
   | `takar_m3` | ৩ মাস | ৳৯০ |

   প্রতিটা **Activate** করুন। In-app product বানাতে Play-তে আগে অন্তত একটা `.aab` আপলোড থাকতে হয় (ধাপ ৫)।
2. **কেনা নিজে থেকে যাচাই (না করলেও চলে):** না করলে Play-তে কেনার পর অনুরোধটা অ্যাডমিন তালিকায় আসবে, আপনি হাতে চালু করবেন। নিজে থেকে চালু করতে:
   - Firebase-এ **Blaze** (ব্যবহার অনুযায়ী বিল) প্ল্যান চালু করুন। এই অ্যাপের মাপে সাধারণত বিনামূল্যের সীমার মধ্যেই থাকে।
   - Google Cloud Console → এই Firebase প্রজেক্ট → **APIs** → **Google Play Android Developer API** চালু করুন।
   - Play Console → **Users and permissions → Invite new users** → ইমেইল দিন `<প্রজেক্ট-আইডি>@appspot.gserviceaccount.com`, অনুমতি **View financial data** আর **Manage orders**।
   - কম্পিউটারে `npm i -g firebase-tools`, তারপর এই ফোল্ডারে `firebase login` আর `firebase deploy --only functions`। কোড `functions/index.js`-এ আছে।
3. **Data safety আর অ্যাপের তথ্য:** উপরের টেবিলে **Purchase history** যোগ হয়েছে। স্টোরের পাতায় "Contains in-app purchases" নিজে থেকে দেখাবে।

## পরে প্রতিবার আপডেট দিতে
- `main`-এ পুশ করলেই নতুন `.aab` তৈরি হয়। ভার্সন নম্বর নিজে থেকে বাড়ে।
- Play Console-এ সংশ্লিষ্ট ট্র্যাকে **Create new release** দিয়ে নতুন `.aab` আপলোড করুন।

## মনে রাখবেন
- **যোগাযোগের ইমেইল:** `privacy.html`, `terms.html`, `delete-account.html` আর `listing.md`-এ engr.ghm@gmail.com বসানো আছে। বদলাতে চাইলে Claude-কে বলুন। এই ইমেইল স্টোরে সবাই দেখবে।
- **নাম:** "টাকার খাতা" নামে অন্য অ্যাপ বা ট্রেডমার্ক আছে কিনা Play Store-এ খুঁজে দেখুন। বেশি টাকা খরচের আগে আইনজীবীর পরামর্শ নিন। শর্তাবলির পাতাটাও একবার আইনজীবীকে দেখিয়ে নেওয়া ভালো।
- **ছবি তোলার অনুমতি:** অ্যাপ শুধু ক্যামেরা আর ইন্টারনেটের অনুমতি চায়। মাইক্রোফোনের অনুমতি সরিয়ে দেওয়া হয়েছে।
- **নতুন বিল্ড ফোনে দেখে নিন:** Android 15/16-এ অ্যাপ এখন পুরো স্ক্রিন জুড়ে আঁকে। প্রথম `.aab` বা APK ফোনে চালিয়ে দেখুন উপরের স্ট্যাটাস বার আর নিচের বোতামের সাথে কিছু ঢেকে যাচ্ছে কিনা।
