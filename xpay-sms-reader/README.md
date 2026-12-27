# xPay SMS Reader (Android App)

এই প্রজেক্টটি **bKash, Nagad, Rocket, এবং Upay**-এর SMS পড়ে Firebase Firestore (`xpay-f1ebb`)-এর `sms_logs` কালেকশনে পাঠায় এবং `orders` কালেকশনের `PENDING` অর্ডার অটোমেটিক `SUCCESS` করে।

## APK বিল্ড করার নিয়ম (GitHub Actions)
1. Firebase Console (`xpay-f1ebb`) থেকে Android app (`com.xpay.smsreader`) যোগ করে `google-services.json` ডাউনলোড করুন।
2. `google-services.json` ফাইলটি `app/` ফোল্ডারের ভেতরে রাখুন (`app/google-services.json`)।
3. এই পুরো ফোল্ডারটি আপনার GitHub রিপোজিটরিতে আপলোড (push) করুন।
4. GitHub-এর **Actions** ট্যাবে গিয়ে `Build Android APK` রান শেষ হলে **Artifacts** থেকে `xpay-sms-reader-apk` ডাউনলোড করুন।
5. ZIP আনজিপ করে `app-debug.apk` ফোনে ইনস্টল করুন এবং SMS পারমিশন দিন।
