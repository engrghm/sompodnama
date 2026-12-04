# গুগল দিয়ে লগইন চালু করা

টাকার খাতায় "গুগল অ্যাকাউন্ট দিয়ে চালিয়ে যান" বোতাম কাজ করবে একটা Firebase প্রজেক্ট থাকলে। প্রজেক্টটা আপনি নিজে খুলবেন (বিনামূল্যের Spark প্ল্যানই যথেষ্ট)। এতে প্রত্যেকের হিসাব ক্লাউডে তার নিজের ফোল্ডারে থাকবে, আর যেকোনো ফোন বা কম্পিউটারে একই হিসাব পাবেন।

## ১. প্রজেক্ট খোলা
1. https://console.firebase.google.com → **Add project** → নাম দিন (যেমন `takar-khata`) → Analytics লাগবে না।

## ২. গুগল লগইন চালু
1. **Build → Authentication → Get started**।
2. **Sign-in method → Google → Enable**, support email বেছে নিয়ে **Save**।
3. **Settings → Authorized domains → Add domain** → `engrghm.github.io`।

## ৩. ডেটাবেস
1. **Build → Firestore Database → Create database** → লোকেশন `asia-south1` (মুম্বাই) → **production mode**।
2. **Rules** ট্যাবে এই রিপোর [firestore.rules](firestore.rules) ফাইলের পুরো লেখা বসিয়ে **Publish** করুন। এতে একজন শুধু নিজের হিসাব পড়তে-লিখতে পারবে।

## ৪. ওয়েবসাইটের কনফিগ
1. **Project settings (⚙) → General → Your apps → Web (`</>`)** → নাম দিন → **Register app**।
2. যে `firebaseConfig = { apiKey: ..., authDomain: ..., projectId: ..., ... }` দেখাবে, পুরোটা কপি করে Claude-কে দিন। এগুলো গোপন চাবি নয়, ওয়েবসাইটের কোডে বসানোর জন্যই বানানো। Claude এটা `index.html`-এর `TK_FIREBASE_CFG`-এ বসিয়ে দেবে।

## ৫. অ্যান্ড্রয়েড অ্যাপ
1. একই Project settings → **Add app → Android**।
   - Package name: `com.sompodnama.takarkhata`
   - SHA-1 (অ্যাপের সাইনিং কী): `E6:6B:69:3B:3A:2D:5A:51:E3:CF:A1:4D:C0:C0:E8:00:27:F9:EE:46`
2. **google-services.json** ডাউনলোড করে `android-app/android/app/` ফোল্ডারে রাখুন, বা Claude-কে জানান কোথায় রেখেছেন।
3. এরপর Claude অ্যাপে নেটিভ গুগল লগইন প্লাগইন যোগ করে নতুন APK বানাবে। (ফাইল ছাড়া প্লাগইন যোগ করলে অ্যাপ খুলতেই বন্ধ হয়ে যায়, তাই এই ধাপ ফাইল পাওয়ার পরে।)

## যা আগে থেকেই তৈরি
- লগইন পাতায় গুগল বোতাম কনফিগ পেলেই দেখা যাবে; না থাকলে লুকানো থাকে।
- ওয়েবসাইটে গুগলের পপআপ দিয়ে লগইন; অ্যান্ড্রয়েডে নেটিভ গুগল লগইন থেকে পাওয়া টোকেন দিয়ে Firebase-এ ঢোকা।
- হিসাব থাকে `users/fb_<আপনার uid>/...`-এ।
