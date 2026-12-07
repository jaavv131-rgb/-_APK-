import React, { useState } from 'react';
import {
  CheckCircle2,
  Copy,
  Cpu,
  Download,
  FileText,
  HelpCircle,
  Image as ImageIcon,
  Layers,
  Lock,
  MessageSquare,
  ShieldCheck,
  Sparkles,
  UserPlus,
  LogIn,
  X,
} from 'lucide-react';
import {
  AiModelsPlatformConfig,
  ApkRelease,
  AppView,
  Lang,
  SiteContentConfig,
} from '../types';
import { formatShortDate, isSafeHttpOrLocalUrl } from '../lib/firebase';
import { UI_COPY } from '../lib/i18n';
import { SyrianFlag } from './SyrianFlag';

interface HomeAndApkSectionProps {
  lang: Lang;
  isSignedIn: boolean;
  siteContent: SiteContentConfig;
  aiConfig: AiModelsPlatformConfig;
  latestRelease: ApkRelease | null;
  releases: ApkRelease[];
  onNavigate: (view: AppView) => void;
  focusDownload?: boolean;
}

export const HomeAndApkSection: React.FC<HomeAndApkSectionProps> = ({
  lang,
  isSignedIn,
  siteContent,
  aiConfig,
  latestRelease,
  releases,
  onNavigate,
  focusDownload = false,
}) => {
  const isAr = lang === 'ar';
  const t = UI_COPY[lang];
  const [copiedSha, setCopiedSha] = useState(false);
  const [showInstallGuide, setShowInstallGuide] = useState(false);

  const safeDownloadHref =
    latestRelease && isSafeHttpOrLocalUrl(latestRelease.downloadUrl)
      ? latestRelease.downloadUrl
      : '/downloads/thawra-plus-v1.0.apk';

  const copySha256 = async (value: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedSha(true);
      setTimeout(() => setCopiedSha(false), 2500);
    } catch {
      // Ignore clipboard permission failure
    }
  };

  const models = [
    {
      tier: 'THAWRA',
      badge: isAr ? 'مجاني دائمًا' : 'Always Free',
      badgeClass: 'badge-green',
      modelId: aiConfig.freeModelId,
      limit: aiConfig.dailyFreeLimit,
      desc: isAr
        ? 'نموذج ذكي وسريع متاح مجانًا لجميع المستخدمين: فهم اللغة العربية واللهجة السورية، الترجمة، التلخيص، الدراسة، الرياضيات، والبرمجة الأساسية.'
        : 'Fast, capable free tier: Arabic & Syrian dialect fluency, translation, summarization, study help, math, and foundational coding.',
      features: isAr
        ? ['فهم اللهجة السورية الفصيحة والمحكية', 'احتفاظ كامل بسياق المحادثة', 'متاح مجانًا حتى دون اشتراك']
        : ['Arabic & Syrian dialect comprehension', 'Full conversation memory', 'Always free without subscription'],
      lockedNote: isAr ? 'مفتوح دائمًا لجميع الحسابات' : 'Unlocked permanently for all accounts',
    },
    {
      tier: 'THAWRA PRO',
      badge: isAr ? 'يتطلب اشتراكًا' : 'Paid Tier',
      badgeClass: 'badge-dark',
      modelId: aiConfig.proModelId,
      limit: aiConfig.dailyProLimit,
      desc: isAr
        ? 'استدلال وتحليل معمّق، برمجة وتصحيح أخطاء متقدم، قراءة الملفات والصور بعمق، والبحث المباشر في الإنترنت مع المقارنات.'
        : 'Deep reasoning, advanced software engineering & debugging, image/document analysis, and live web research & comparisons.',
      features: isAr
        ? ['تحليل المستندات والصور بدقة عالية', 'بحث حي بالإنترنت ومقارنة النتائج', 'مشمول بالتجربة المجانية 30 يومًا']
        : ['Deep document & image analysis', 'Live web search & synthesis', 'Included in the 30-day launch trial'],
      lockedNote: isAr ? 'يتطلب التجربة النشطة أو اشتراكًا' : 'Requires active trial or subscription',
    },
    {
      tier: 'THAWRA PLUS',
      badge: isAr ? 'اشتراك مميز' : 'Flagship Tier',
      badgeClass: 'badge-red',
      modelId: aiConfig.plusModelId,
      limit: aiConfig.dailyPlusLimit,
      desc: isAr
        ? 'أقوى نماذج المنصة: تنفيذ المهام المعقدة خطوة بخطوة، إنشاء وتعديل الصور بالذكاء الاصطناعي، وتوليد ملفات PDF وWord وHTML ومختبر الكود.'
        : 'Flagship multi-step agentic engine: AI image generation & editing, plus automated PDF, Word, HTML, and CodeLab project exports.',
      features: isAr
        ? ['توليد وتعديل الصور بالذكاء الاصطناعي', 'تصدير فوري لملفات PDF وWord وHTML', 'فتح كامل مع أي باقة أسبوعية/شهرية/سنوية']
        : ['AI image generation & editing', 'Instant PDF, Word & HTML export', 'Unlocked by Weekly/Monthly/Yearly plans'],
      lockedNote: isAr ? 'أقصى ذكاء وتنفيذ آلي للمهام' : 'Peak intelligence & automated execution',
    },
  ];

  const landmarks = [
    {
      img: '/assets/img_bosra_theater.jpg',
      title: isAr ? 'مدرج بصرى الشام — الواجهة الرئيسية' : 'Bosra Amphitheater — Core Identity',
      desc: isAr
        ? 'واجهة عربية متكاملة وتصميم مستوحى من التراث السوري العريق.'
        : 'Authentic RTL Arabic interface anchored in Syrian architectural heritage.',
    },
    {
      img: '/assets/img_damascus_umayyad.jpg',
      title: isAr ? 'استوديو الذكاء الاصطناعي والملفات' : 'AI Studio & Document Exports',
      desc: isAr
        ? 'محادثات سياقية، توليد صور احترافية، وتصدير ملفات Word وPDF مباشرة.'
        : 'Context-aware AI chat, image creation, and instant PDF/Word document generation.',
    },
    {
      img: '/assets/img_aleppo_citadel.jpg',
      title: isAr ? 'مختبر الأكواد والشيفرات' : 'CodeLab & Engineering Assistant',
      desc: isAr
        ? 'بناء مشاريع برمجية متكاملة مع فحص الأخطاء وتجهيز الحزم.'
        : 'Interactive software scaffolding, debugging, and project file exports.',
    },
    {
      img: '/assets/img_hama_norias.jpg',
      title: isAr ? 'الفضاء الاجتماعي السوري' : 'Syrian Community Space',
      desc: isAr
        ? 'نشر الأفكار والتفاعل بين المستخدمين عبر المحافظات السورية في وقت حقيقي.'
        : 'Real-time community feed connecting users across Syrian governorates.',
    },
  ];

  return (
    <div>
      {!focusDownload && (
        <section className="container">
          <div className="hero">
            <img
              src="/assets/img_bosra_theater.jpg"
              alt={isAr ? 'مدرج بصرى الشام الأثري' : 'Bosra Roman Theater'}
              className="hero-bg"
            />
            <div className="hero-overlay" />

            <div className="hero-content">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap' }}>
                <SyrianFlag width={40} height={26} />
                <span className="badge" style={{ background: 'rgba(255,255,255,0.16)', color: '#fff' }}>
                  <Sparkles size={14} />
                  {isAr ? 'متزامن لحظيًا مع تطبيق الأندرويد' : 'Real-Time Sync with Android App'}
                </span>
              </div>

              <h1>{isAr ? siteContent.heroTitleAr : siteContent.heroTitleEn}</h1>
              <p className="hero-sub">
                {isAr ? siteContent.heroSubtitleAr : siteContent.heroSubtitleEn}
              </p>

              <div className="hero-actions">
                <a
                  href={safeDownloadHref}
                  download={latestRelease?.fileName || 'thawra-plus-v1.0.apk'}
                  className="btn btn-primary"
                  onClick={() => setShowInstallGuide(true)}
                >
                  <Download size={18} />
                  {t.downloadCta} {latestRelease ? `(v${latestRelease.versionName})` : ''}
                </a>

                {isSignedIn ? (
                  <button
                    type="button"
                    className="btn"
                    style={{ background: '#ffffff', color: '#0d1411' }}
                    onClick={() => onNavigate('dashboard')}
                  >
                    <Layers size={18} />
                    {t.navDashboard}
                  </button>
                ) : (
                  <>
                    <button
                      type="button"
                      className="btn"
                      style={{ background: '#ffffff', color: '#0d1411' }}
                      onClick={() => onNavigate('auth')}
                    >
                      <LogIn size={18} />
                      {t.loginCta}
                    </button>
                    <button
                      type="button"
                      className="btn btn-crimson"
                      onClick={() => onNavigate('auth')}
                    >
                      <UserPlus size={18} />
                      {t.registerCta}
                    </button>
                  </>
                )}
              </div>
            </div>

            <div className="hero-visual">
              <div
                className="card"
                style={{
                  background: 'rgba(17, 24, 21, 0.86)',
                  borderColor: 'rgba(255,255,255,0.2)',
                  color: '#fff',
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: '1rem', marginBottom: '1rem' }}>
                  <img
                    src="/assets/ic_thawra_logo.jpg"
                    alt="تورة AI"
                    style={{ width: 64, height: 64, borderRadius: 16, border: '2px solid #007A3D' }}
                  />
                  <div>
                    <div style={{ fontWeight: 900, fontSize: '1.25rem' }}>تورة AI</div>
                    <div style={{ color: '#9ee8bf', fontSize: '0.9rem' }}>
                      {isAr ? 'الإصدار الرسمي المتاح للتحميل المباشر' : 'Official Direct APK Release'}
                    </div>
                  </div>
                </div>
                <div style={{ display: 'grid', gap: '0.6rem', fontSize: '0.9rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <span style={{ opacity: 0.78 }}>{isAr ? 'رقم الإصدار:' : 'Version:'}</span>
                    <strong>v{latestRelease?.versionName || '1.0'}</strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <span style={{ opacity: 0.78 }}>{isAr ? 'الحجم الفعلي:' : 'File Size:'}</span>
                    <strong>{latestRelease?.fileSizeReadable || '33.4 MB'}</strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <span style={{ opacity: 0.78 }}>{isAr ? 'فترة التجربة:' : 'Launch Trial:'}</span>
                    <strong>{isAr ? '30 يومًا مجانًا' : '30 Days Free'}</strong>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <span style={{ opacity: 0.78 }}>{isAr ? 'وسائل الدفع:' : 'Payments:'}</span>
                    <strong>{isAr ? 'شام كاش · سيريتل · MTN' : 'Sham · Syriatel · MTN'}</strong>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>
      )}

      {/* APK Download Center (Public — No Login Required) */}
      <section className="section container" id="download">
        <div className="section-header">
          <span className="badge badge-green">
            <ShieldCheck size={14} />
            {isAr ? 'تحميل مباشر وآمن بصيغة APK' : 'Direct Verified APK Package'}
          </span>
          <h2>{isAr ? 'تنزيل تطبيق تورة AI للأندرويد' : 'Download تورة AI for Android'}</h2>
          <p>
            {isAr
              ? 'ملف تثبيت APK حقيقي ومفحوص بالتجزئة الرقمية SHA-256، متاح للتنزيل المباشر دون الحاجة لتسجيل الدخول.'
              : 'Genuine compiled Android APK package verified with SHA-256 checksum. Instant direct download without sign-in.'}
          </p>
        </div>

        <div className="grid-2">
          <div className="card" style={{ borderColor: 'var(--sy-green)' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.75rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
                <img
                  src="/assets/ic_thawra_logo.jpg"
                  alt="تورة AI Icon"
                  style={{ width: 54, height: 54, borderRadius: 14 }}
                />
                <div>
                  <h3 style={{ margin: 0, fontWeight: 900 }}>
                    تورة AI v{latestRelease?.versionName || '1.0'}
                  </h3>
                  <div style={{ fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
                    {latestRelease?.fileName || 'thawra-plus-v1.0.apk'} ·{' '}
                    {latestRelease?.minAndroidVersion || 'Android 8.0+'}
                  </div>
                </div>
              </div>
              <span className="badge badge-green">{isAr ? 'أحدث إصدار' : 'Latest Build'}</span>
            </div>

            <p style={{ margin: '1rem 0', color: 'var(--text-secondary)' }}>
              {isAr
                ? latestRelease?.releaseNotesAr || siteContent.aboutAppAr
                : latestRelease?.releaseNotesEn || siteContent.aboutAppEn}
            </p>

            <div className="grid-3" style={{ marginBottom: '1rem', background: 'var(--bg-elevated)', padding: '0.85rem', borderRadius: 14 }}>
              <div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                  {isAr ? 'رقم الإصدار' : 'Version'}
                </div>
                <strong>
                  v{latestRelease?.versionName || '1.0'} (Build {latestRelease?.versionCode || 1})
                </strong>
              </div>
              <div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                  {isAr ? 'حجم الملف' : 'File Size'}
                </div>
                <strong>{latestRelease?.fileSizeReadable || '33.4 MB'}</strong>
              </div>
              <div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                  {isAr ? 'آخر تحديث' : 'Last Updated'}
                </div>
                <strong>{formatShortDate(latestRelease?.updatedAt, lang)}</strong>
              </div>
            </div>

            {latestRelease?.sha256 && (
              <div
                style={{
                  background: 'var(--bg-primary)',
                  border: '1px solid var(--border-color)',
                  borderRadius: 12,
                  padding: '0.75rem',
                  marginBottom: '1.1rem',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.25rem' }}>
                  <span style={{ fontSize: '0.78rem', fontWeight: 700, color: 'var(--text-secondary)' }}>
                    SHA-256 Checksum ({isAr ? 'للتأكد من سلامة الحزمة' : 'Package Integrity'})
                  </span>
                  <button
                    type="button"
                    className="btn-outline"
                    style={{ padding: '0.2rem 0.6rem', fontSize: '0.78rem', borderRadius: 8 }}
                    onClick={() => copySha256(latestRelease.sha256)}
                  >
                    <Copy size={13} />
                    {copiedSha ? (isAr ? 'تم النسخ' : 'Copied') : isAr ? 'نسخ' : 'Copy'}
                  </button>
                </div>
                <div className="mono" style={{ fontSize: '0.76rem', wordBreak: 'break-all', color: 'var(--sy-green)' }}>
                  {latestRelease.sha256}
                </div>
              </div>
            )}

            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem' }}>
              <a
                href={safeDownloadHref}
                download={latestRelease?.fileName || 'thawra-plus-v1.0.apk'}
                className="btn btn-primary"
                style={{ flex: 1 }}
                onClick={() => setShowInstallGuide(true)}
              >
                <Download size={18} />
                {t.downloadCta}
              </a>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setShowInstallGuide(true)}
              >
                <HelpCircle size={18} />
                {isAr ? 'خطوات التثبيت' : 'Install Guide'}
              </button>
            </div>
          </div>

          {/* Previous Releases & Compatibility */}
          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Layers size={20} color="var(--sy-green)" />
              {isAr ? 'سجل الإصدارات السابقة والحالية' : 'Release Version History'}
            </h3>
            {releases.length === 0 ? (
              <p style={{ color: 'var(--text-secondary)' }}>
                {isAr ? 'الإصدار 1.0 متاح للتحميل.' : 'Version 1.0 is ready for download.'}
              </p>
            ) : (
              <div style={{ display: 'grid', gap: '0.75rem' }}>
                {releases.map((rel) => {
                  const href = isSafeHttpOrLocalUrl(rel.downloadUrl)
                    ? rel.downloadUrl
                    : '/downloads/thawra-plus-v1.0.apk';
                  return (
                    <div
                      key={rel.id || rel.versionName}
                      style={{
                        border: '1px solid var(--border-color)',
                        borderRadius: 14,
                        padding: '0.85rem',
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        gap: '0.75rem',
                        flexWrap: 'wrap',
                      }}
                    >
                      <div>
                        <div style={{ fontWeight: 800 }}>
                          v{rel.versionName}{' '}
                          {rel.isLatest && (
                            <span className="badge badge-green" style={{ marginInlineStart: 6 }}>
                              {isAr ? 'الأحدث' : 'Latest'}
                            </span>
                          )}
                        </div>
                        <div style={{ fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                          {rel.fileSizeReadable} · {formatShortDate(rel.updatedAt, lang)}
                        </div>
                      </div>
                      <a
                        href={href}
                        download={rel.fileName}
                        className="btn btn-outline"
                        style={{ padding: '0.45rem 0.9rem', minHeight: 38 }}
                      >
                        <Download size={15} />
                        APK
                      </a>
                    </div>
                  );
                })}
              </div>
            )}

            <div className="alert alert-info" style={{ marginTop: '1rem', marginBottom: 0 }}>
              <CheckCircle2 size={18} style={{ flexShrink: 0, marginTop: 3 }} />
              <div style={{ fontSize: '0.86rem' }}>
                {isAr
                  ? 'يعمل التطبيق بنظام Android 8.0 فأحدث مع تزامن فوري للرسائل والاشتراكات مع حسابك على هذا الموقع.'
                  : 'Compatible with Android 8.0+ with instant cloud sync for chats, support tickets, and subscriptions.'}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 3 AI Models Showcase */}
      {!focusDownload && (
        <section className="section container" id="models">
          <div className="section-header">
            <span className="badge badge-green">
              <Cpu size={14} />
              THAWRA · PRO · PLUS
            </span>
            <h2>{t.modelsTitle}</h2>
            <p>{t.modelsSub}</p>
          </div>

          <div className="grid-3">
            {models.map((m) => (
              <div key={m.tier} className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
                <div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.8rem' }}>
                    <h3 style={{ margin: 0, fontWeight: 900, fontSize: '1.3rem' }}>{m.tier}</h3>
                    <span className={`badge ${m.badgeClass}`}>{m.badge}</span>
                  </div>
                  <p style={{ color: 'var(--text-secondary)', fontSize: '0.94rem' }}>{m.desc}</p>
                  <ul style={{ paddingInlineStart: '1.2rem', margin: '0.75rem 0', fontSize: '0.9rem' }}>
                    {m.features.map((feat) => (
                      <li key={feat} style={{ marginBottom: '0.35rem' }}>{feat}</li>
                    ))}
                  </ul>
                </div>

                <div style={{ borderTop: '1px solid var(--border-color)', paddingTop: '0.75rem', marginTop: '0.75rem', fontSize: '0.82rem', color: 'var(--text-secondary)' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <span>{isAr ? 'المحرك السحابي:' : 'Engine:'}</span>
                    <span className="mono">{m.modelId}</span>
                  </div>
                  <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: '0.25rem' }}>
                    <span>{isAr ? 'الحد اليومي:' : 'Daily Quota:'}</span>
                    <strong>{m.limit} {isAr ? 'رسالة/يوم' : 'msgs/day'}</strong>
                  </div>
                </div>
              </div>
            ))}
          </div>

          <div style={{ textAlign: 'center', marginTop: '1.75rem' }}>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => onNavigate('subscriptions')}
            >
              <Lock size={17} />
              {isAr ? 'استعرض خطط الاشتراك بالليرة السورية الجديدة' : 'Explore SYP Subscription Plans'}
            </button>
          </div>
        </section>
      )}

      {/* Gallery & Features */}
      {!focusDownload && (
        <section className="section container" id="features">
          <div className="section-header">
            <span className="badge badge-dark">
              <ImageIcon size={14} />
              {isAr ? 'الهوية البصرية والوظائف' : 'Visual Identity & Capabilities'}
            </span>
            <h2>{t.galleryTitle}</h2>
            <p>{t.gallerySub}</p>
          </div>

          <div className="grid-4">
            {landmarks.map((item) => (
              <div key={item.img} className="card" style={{ padding: '1rem' }}>
                <img src={item.img} alt={item.title} className="gallery-img" loading="lazy" />
                <h4 style={{ margin: '0 0 0.35rem', fontWeight: 800 }}>{item.title}</h4>
                <p style={{ margin: 0, fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
                  {item.desc}
                </p>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* FAQ & Support */}
      {!focusDownload && (
        <section className="section container" id="faq">
          <div className="section-header">
            <span className="badge badge-green">
              <MessageSquare size={14} />
              {isAr ? 'المساعدة والأسئلة المتكررة' : 'FAQ & Support'}
            </span>
            <h2>{t.faqTitle}</h2>
          </div>

          <div className="grid-3">
            {siteContent.faqs.map((faq, idx) => (
              <div key={idx} className="card">
                <h4 style={{ marginTop: 0, color: 'var(--sy-green)' }}>
                  {isAr ? faq.questionAr : faq.questionEn}
                </h4>
                <p style={{ marginBottom: 0, fontSize: '0.92rem', color: 'var(--text-secondary)' }}>
                  {isAr ? faq.answerAr : faq.answerEn}
                </p>
              </div>
            ))}
          </div>

          <div className="card" style={{ marginTop: '1.5rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
            <div>
              <h3 style={{ margin: '0 0 0.25rem' }}>
                {isAr ? 'هل تحتاج إلى دعم فني مباشر؟' : 'Need direct technical support?'}
              </h3>
              <p style={{ margin: 0, color: 'var(--text-secondary)' }}>
                {isAr
                  ? `افتح تذكرة دعم متزامنة من لوحة المستخدم أو راسلنا على ${siteContent.supportEmail}`
                  : `Open a synced support ticket in your dashboard or email ${siteContent.supportEmail}`}
              </p>
            </div>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => onNavigate(isSignedIn ? 'dashboard' : 'auth')}
            >
              <FileText size={17} />
              {isSignedIn
                ? isAr ? 'فتح تذكرة دعم الآن' : 'Open Support Ticket'
                : isAr ? 'سجّل الدخول للتواصل' : 'Sign In for Support'}
            </button>
          </div>
        </section>
      )}

      {/* Android Installation Instructions Modal */}
      {showInstallGuide && (
        <div className="modal-backdrop" onClick={() => setShowInstallGuide(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
              <h3 style={{ margin: 0 }}>
                {isAr ? 'إرشادات تثبيت تطبيق تورة AI (APK)' : 'How to Install تورة AI APK'}
              </h3>
              <button
                type="button"
                className="btn-icon"
                aria-label="Close"
                onClick={() => setShowInstallGuide(false)}
              >
                <X size={18} />
              </button>
            </div>

            <ol style={{ paddingInlineStart: '1.25rem', lineHeight: 1.9 }}>
              <li>
                {isAr
                  ? `إذا لم يبدأ التحميل تلقائيًا، اضغط على زر التنزيل لحفظ ملف ${latestRelease?.fileName || 'thawra-plus-v1.0.apk'}.`
                  : `Confirm saving ${latestRelease?.fileName || 'thawra-plus-v1.0.apk'} on your Android phone.`}
              </li>
              <li>
                {isAr
                  ? 'افتح الملف من إشعار التحميلات أو تطبيق مدير الملفات.'
                  : 'Tap the downloaded APK file from your browser notifications or File Manager.'}
              </li>
              <li>
                {isAr
                  ? 'عند ظهور رسالة الأمان «التثبيت من مصادر غير معروفة»، اختر السماح لهذا المتصفح.'
                  : 'If prompted, enable "Install unknown apps" permission for your browser.'}
              </li>
              <li>
                {isAr
                  ? 'ثبّت التطبيق ثم سجّل الدخول بنفس بريدك وكلمة المرور من هذا الموقع لتجد اشتراكك وتاريخك جاهزًا.'
                  : 'Install and sign in using your website email/Google account — everything syncs instantly.'}
              </li>
            </ol>

            <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end', marginTop: '1.25rem' }}>
              <a
                href={safeDownloadHref}
                download={latestRelease?.fileName || 'thawra-plus-v1.0.apk'}
                className="btn btn-primary"
              >
                <Download size={16} />
                {isAr ? 'إعادة تحميل APK' : 'Download Again'}
              </a>
              <button type="button" className="btn btn-outline" onClick={() => setShowInstallGuide(false)}>
                {isAr ? 'إغلاق' : 'Close'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
