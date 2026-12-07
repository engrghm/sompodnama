// টাকার খাতা: optional relay for Auto sync on the website (see API-SYNC.md).
// A Cloudflare Worker that passes a signed, read-only request on to one of five exchanges that refuse
// requests coming straight from a web page. The page calls it as  <worker address>?u=<encoded exchange address>.
// It keeps nothing and logs nothing. It sees the API key and the signature of each request, never the secret.
// Deploy it only in your own Cloudflare account.

// the only site allowed to use this relay
const ALLOWED_ORIGINS = ["https://engrghm.github.io"];
// the only places a request may be passed on to
const ALLOWED_HOSTS = ["api.binance.com", "api.kucoin.com", "api.bitget.com", "api.gateio.ws", "api.mexc.com"];
// the only headers passed on: each exchange's key, signature, timestamp and passphrase headers
const PASS_HEADERS = [
  "x-mbx-apikey",                                                                                         // Binance
  "kc-api-key", "kc-api-sign", "kc-api-timestamp", "kc-api-passphrase", "kc-api-key-version",             // KuCoin
  "access-key", "access-sign", "access-timestamp", "access-passphrase", "locale",                         // Bitget
  "key", "sign", "timestamp",                                                                             // Gate.io
  "x-mexc-apikey",                                                                                        // MEXC
  "content-type", "accept",
];

function cors(origin) {
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Access-Control-Allow-Headers": PASS_HEADERS.join(", "),
    "Access-Control-Max-Age": "86400",
    "Vary": "Origin",
    "Cache-Control": "no-store",
  };
}
const plain = (status, text, headers = {}) => new Response(text, { status, headers: { "Content-Type": "text/plain; charset=utf-8", ...headers } });

export default {
  async fetch(request) {
    const origin = request.headers.get("Origin") || "";
    if (!ALLOWED_ORIGINS.includes(origin)) return plain(403, "this relay serves one site only");
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: cors(origin) });
    if (request.method !== "GET") return plain(405, "only reading is passed on", cors(origin));

    let target;
    try { target = new URL(new URL(request.url).searchParams.get("u") || ""); } catch (_) { return plain(400, "no address to pass on", cors(origin)); }
    if (target.protocol !== "https:" || !ALLOWED_HOSTS.includes(target.hostname) || target.port || target.username || target.password) return plain(403, "this address is not on the list", cors(origin));

    const headers = new Headers();
    for (const name of PASS_HEADERS) { const v = request.headers.get(name); if (v !== null) headers.set(name, v); }

    let upstream;
    try { upstream = await fetch(target.toString(), { method: "GET", headers, redirect: "manual" }); }
    catch (_) { return plain(502, "the exchange could not be reached", cors(origin)); }

    const out = new Headers(cors(origin));
    out.set("Content-Type", upstream.headers.get("Content-Type") || "application/json");
    return new Response(upstream.body, { status: upstream.status, headers: out });
  },
};
