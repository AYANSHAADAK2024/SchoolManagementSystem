School Management System Android APK project

এই প্রজেক্টটি আপনার দেওয়া Apps Script Web App URL-কে Android WebView অ্যাপের ভিতরে চালায়।
App name: School Management System
Minimum Android: 6.0 (API 23); Android 12 supported.

APK তৈরি:
1) GitHub-এ নতুন repository তৈরি করুন: SchoolManagementSystem
2) এই ZIP-এর ভিতরের সব ফাইল repository-তে upload করুন (root-এ settings.gradle, build.gradle, app/ এবং .github/ থাকবে)।
3) Actions tab খুলুন। Build Android APK workflow শেষ হলে Artifacts থেকে School-Management-System-APK download করুন।
4) ZIP extract করে app-debug.apk Android ফোনে install করুন।

গুরুত্বপূর্ণ সীমাবদ্ধতা:
- এটি প্রথম Android wrapper build: বিদ্যমান hosted School Management website-কে অ্যাপের মধ্যে দেখায়।
- বর্তমান HTML-এর AutoFill Mapping কেবল সংরক্ষণ করে; সব তৃতীয়-পক্ষ website-এ বাস্তব AutoFill এখনো যুক্ত হয়নি। প্রতিটি website-এর form selector/mapping পরীক্ষা করে আলাদা অনুমোদিত integration দরকার।
- CAPTCHA, OTP এবং Submit স্বয়ংক্রিয়ভাবে করা হয় না।
- APK build এই পরিবেশে করা হয়নি; GitHub Actions দিয়ে build করতে হবে।
- Backend/Script Properties পরিবর্তন করা হয়নি।
