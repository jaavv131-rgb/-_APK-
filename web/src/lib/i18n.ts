import { Lang } from '../types';

export const SYRIAN_GOVERNORATES = [
  { ar: 'دمشق', en: 'Damascus' },
  { ar: 'ريف دمشق', en: 'Rif Dimashq' },
  { ar: 'حلب', en: 'Aleppo' },
  { ar: 'درعا', en: 'Daraa' },
  { ar: 'حمص', en: 'Homs' },
  { ar: 'حماة', en: 'Hama' },
  { ar: 'اللاذقية', en: 'Latakia' },
  { ar: 'طرطوس', en: 'Tartus' },
  { ar: 'إدلب', en: 'Idlib' },
  { ar: 'دير الزور', en: 'Deir ez-Zor' },
  { ar: 'الرقة', en: 'Raqqa' },
  { ar: 'الحسكة', en: 'Al-Hasakah' },
  { ar: 'السويداء', en: 'As-Suwayda' },
  { ar: 'القنيطرة', en: 'Quneitra' },
];

export const DEFAULT_SITE_CONTENT = {
  heroTitleAr: 'تورة AI | الذكاء الاصطناعي السوري الشامل',
  heroTitleEn: 'تورة AI | Complete Syrian AI Platform',
  heroSubtitleAr:
    'منصة واحدة متزامنة بين تطبيق الأندرويد والموقع الرسمي: ثلاثة نماذج ذكاء اصطناعي مستقلة، إنشاء وتعديل الصور والملفات، مساحة مجتمعية سورية، واشتراكات مرنة بالليرة السورية الجديدة.',
  heroSubtitleEn:
    'One unified ecosystem synced live between the Android app and official website: three independent AI models, image & document studio, Syrian community space, and flexible SYP subscriptions.',
  aboutAppAr:
    'صُمم تورة AI ليكون مساعدك الذكي اليومي باللغة العربية واللهجة السورية، مع حساب موحّد يربط الهاتف بالمتصفح في اللحظة نفسها.',
  aboutAppEn:
    'Designed to serve as your daily intelligent companion in Arabic and Syrian dialect, powered by a single unified account synced across Android and Web.',
  supportEmail: 'smadya005@gmail.com',
  faqs: [
    {
      questionAr: 'هل يعمل الحساب نفسه على الموقع وتطبيق الأندرويد؟',
      answerAr:
        'نعم، الموقع والتطبيق متصلان بنفس قاعدة البيانات ونظام الحسابات. بمجرد إنشاء حساب أو تفعيل اشتراك في أحدهما يظهر فورًا في الآخر.',
      questionEn: 'Does the same account work on both the website and the Android app?',
      answerEn:
        'Yes. Both the website and Android app connect to the exact same Firebase Auth and Firestore database in real time.',
    },
    {
      questionAr: 'كم مدة التجربة المجانية عند الإطلاق؟',
      answerAr:
        'جميع الحسابات تحصل على فترة تجريبية شاملة لمدة 30 يومًا عند الإطلاق (تُقيَّم عبر ساعة الخادم)، بينما يبقى نموذج THAWRA مجانيًا دائمًا.',
      questionEn: 'How long is the launch free trial?',
      answerEn:
        'Every account receives a server-verified 30-day launch trial of paid AI tiers, while the THAWRA model remains free forever.',
    },
    {
      questionAr: 'كيف يتم تفعيل الاشتراك بعد التحويل عبر شام كاش أو سيريتل كاش أو MTN كاش؟',
      answerAr:
        'بعد إدخال رقم عملية التحويل وإرفاق صورة الإيصال، تصبح حالة الطلب «قيد المراجعة» ولا يتم التفعيل تلقائيًا إلا بعد مراجعة المطوّر واعتماده.',
      questionEn: 'How is a subscription activated after manual wallet payment?',
      answerEn:
        'After submitting your transaction reference and receipt screenshot, the request enters Pending Review and is activated only after developer verification.',
    },
  ],
};

export const UI_COPY = {
  ar: {
    appName: 'تورة AI',
    appSub: 'المنصة السورية الذكية',
    navHome: 'الرئيسية',
    navDownload: 'تحميل التطبيق APK',
    navPlans: 'الباقات والاشتراكات',
    navAuth: 'تسجيل الدخول',
    navDashboard: 'حسابي',
    navDeveloper: 'لوحة المطور',
    downloadCta: 'تحميل تطبيق تورة AI',
    registerCta: 'إنشاء حساب جديد',
    loginCta: 'تسجيل الدخول',
    faqTitle: 'الأسئلة الشائعة والدعم الفني',
    modelsTitle: 'ثلاثة نماذج ذكاء اصطناعي مستقلة',
    modelsSub: 'اختر المستوى المناسب لمهامك اليومية، البرمجة، البحث الحي، وتوليد الصور والملفات',
    galleryTitle: 'لقطات وهوية التطبيق',
    gallerySub: 'هوية سورية أصيلة مستوحاة من بصرى الشام، دمشق، حلب، حماة، واللاذقية',
  },
  en: {
    appName: 'تورة AI',
    appSub: 'Syrian Smart Platform',
    navHome: 'Home',
    navDownload: 'Download APK',
    navPlans: 'Subscriptions',
    navAuth: 'Sign In',
    navDashboard: 'My Dashboard',
    navDeveloper: 'Developer Admin',
    downloadCta: 'Download تورة AI App',
    registerCta: 'Create Account',
    loginCta: 'Sign In',
    faqTitle: 'Frequently Asked Questions & Support',
    modelsTitle: 'Three Independent AI Models',
    modelsSub: 'Pick the right tier for everyday Arabic chat, coding, live web search, and media generation',
    galleryTitle: 'Syrian Visual Identity & App Preview',
    gallerySub: 'Authentic Syrian heritage spanning Bosra, Damascus, Aleppo, Hama, and Latakia',
  },
} satisfies Record<Lang, Record<string, string>>;
