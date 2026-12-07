# الموقع الرسمي لتطبيق THAWRA PLUS | ثورة بلس

الموقع متصل مباشرة بنفس قاعدة بيانات **Firebase Firestore** ونظام **Firebase Authentication** الخاص بتطبيق الأندرويد:
- **Project ID**: `gen-lang-client-0754255528`
- **Firestore Database**: `ai-studio-android-thawrapl-af3a1b81-1e41-4a51-8074-e6b3e23b433f`
- **مسار ملف APK الرسمي المدمج**: `/downloads/thawra-plus-v1.0.apk` أو عبر الخادم `/api/apk/download`

## 1. التشغيل كخادم متكامل (Full-Stack Node.js + Express + APK Upload API)
```bash
npm --prefix web install
npm --prefix web run build
PORT=8080 npm --prefix web start
```
يدعم الخادم:
- تقديم واجهة الموقع الرسمية المبنية داخل `web/dist`
- تنزيل APK مباشر مع ترويسة `application/vnd.android.package-archive` والتحقق من التجزئة `SHA-256`
- رفع وتحديث إصدارات `.apk` من لوحة تحكم المطوّر (`POST /api/apk/upload`) بعد التحقق من رمز Firebase ID Token لبريد المطوّر
- حماية ضد محاولات الدخول المفرطة (`/api/auth/rate-check`)

## 2. النشر عبر Firebase Hosting وربط الدومين
```bash
npm --prefix web run build
firebase deploy --only hosting,firestore
```
بعد النشر:
1. أضف رابط الموقع (أو الدومين المخصص) في **Firebase Console → Authentication → Settings → Authorized domains** ليعمل تسجيل الدخول عبر Google بسلاسة.
2. لربط نطاق مخصص (Custom Domain)، افتح **Firebase Hosting → Add custom domain** وأضف سجلات `A` / `TXT` لدى مزوّد الدومين ليتم تفعيل شهادة SSL تلقائيًا.
