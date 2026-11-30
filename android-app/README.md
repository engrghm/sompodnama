# টাকার খাতা — অ্যান্ড্রয়েড মোবাইল অ্যাপ (`com.sompodnama.takarkhata`)

এই ডিরেক্টরিতে **টাকার খাতা**-র সম্পূর্ণ নেটিভ Capacitor Android Studio প্রোজেক্ট রয়েছে।

## উপায় ১: কোনো বিল্ড ছাড়াই সরাসরি ফোন থেকে অ্যাপ ইনস্টল (PWA)
যেকোনো লাইভ HTTPS ওয়েবসাইটে (`index.html`, `manifest.webmanifest`, `sw.js`, `icons/`) হোস্ট করার পর অ্যান্ড্রয়েড ফোনের **Chrome** ব্রাউজারে ওপেন করলে ওপরের **"অ্যাপ ইনস্টল"** ব্যানার (বা Chrome মেনু → *Install app*) দিয়ে সরাসরি ফোনের হোম-স্ক্রিনে নেটিভ অ্যাপের মতো ইনস্টল ও অফলাইনে ব্যবহার করা যাবে।

## উপায় ২: সরাসরি `.apk` ফাইল তৈরি (GitHub Actions — পিসিতে Android Studio ছাড়াই)
1. পুরো প্রোজেক্টটি GitHub রিপোজিটরিতে পুশ করুন।
2. GitHub → **Actions** ট্যাবে গিয়ে **Build Takar Khata Android APK** চালান (অথবা পুশের সাথে সাথেই অটো চলবে)।
3. বিল্ড শেষে **`takar-khata-android-debug-apk`** (`app-debug.apk`) ডাউনলোড করে সরাসরি অ্যান্ড্রয়েড ফোনে ইনস্টল করুন।

## উপায় ৩: নিজের পিসিতে Android Studio দিয়ে `.apk` / `.aab` তৈরি
1. পিসিতে **Android Studio** ও **JDK 17** ইনস্টল করুন।
2. `index.html`-এ কোনো পরিবর্তন করলে আগে সিঙ্ক করুন:
   ```bash
   cd android-app
   npm run sync
   ```
3. Android Studio-তে `android-app/android/` ফোল্ডার খুলুন (অথবা `npm run open`) এবং **Build → Build Bundle(s) / APK(s) → Build APK(s)** চাপুন।
