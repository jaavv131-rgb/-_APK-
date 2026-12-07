import React, { useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, User } from 'firebase/auth';
import {
  collection,
  doc,
  onSnapshot,
  orderBy,
  query,
} from 'firebase/firestore';
import {
  CreditCard,
  Download,
  Globe2,
  Home,
  LayoutDashboard,
  LogIn,
  Menu,
  Moon,
  Shield,
  Sun,
  X,
} from 'lucide-react';
import {
  AiModelsPlatformConfig,
  ApkRelease,
  AppView,
  Lang,
  PaymentGatewayConfig,
  PlatformTrialConfig,
  SiteContentConfig,
  ThemeMode,
  UserAccount,
  UserSubscription,
} from './types';
import {
  auth,
  db,
  DEFAULT_AI_CONFIG,
  DEFAULT_PAYMENT_CONFIG,
  DEFAULT_TRIAL_CONFIG,
  ensureUserProfileInitialized,
  evaluateAccess,
  isDeveloperUser,
  syncServerTimeMillis,
  toMillis,
} from './lib/firebase';
import { DEFAULT_SITE_CONTENT, UI_COPY } from './lib/i18n';
import { SyrianFlag } from './components/SyrianFlag';
import { HomeAndApkSection } from './components/HomeAndApkSection';
import { AuthSection } from './components/AuthSection';
import { SubscriptionsSection } from './components/SubscriptionsSection';
import { UserDashboard } from './components/UserDashboard';
import { DeveloperDashboard } from './components/DeveloperDashboard';

function viewFromPathname(pathname: string): AppView {
  const clean = pathname.replace(/\/+$/, '').toLowerCase();
  if (clean === '/download') return 'download';
  if (clean === '/subscriptions') return 'subscriptions';
  if (clean === '/auth') return 'auth';
  if (clean === '/dashboard') return 'dashboard';
  if (clean === '/developer') return 'developer';
  return 'home';
}

function pathnameForView(view: AppView): string {
  return view === 'home' ? '/' : `/${view}`;
}

export function App() {
  const [lang, setLang] = useState<Lang>('ar');
  const [theme, setTheme] = useState<ThemeMode>('light');
  const [view, setView] = useState<AppView>(() =>
    typeof window !== 'undefined' ? viewFromPathname(window.location.pathname) : 'home'
  );
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  const [user, setUser] = useState<User | null>(null);
  const [account, setAccount] = useState<UserAccount | null>(null);
  const [subscription, setSubscription] = useState<UserSubscription | null>(null);
  const [serverNowMs, setServerNowMs] = useState<number>(Date.now());
  const [serverTimeSynced, setServerTimeSynced] = useState(false);

  const [trialConfig, setTrialConfig] = useState<PlatformTrialConfig>(DEFAULT_TRIAL_CONFIG);
  const [paymentConfig, setPaymentConfig] = useState<PaymentGatewayConfig>(DEFAULT_PAYMENT_CONFIG);
  const [aiConfig, setAiConfig] = useState<AiModelsPlatformConfig>(DEFAULT_AI_CONFIG);
  const [siteContent, setSiteContent] = useState<SiteContentConfig>(DEFAULT_SITE_CONTENT);

  const [serverLatestRelease, setServerLatestRelease] = useState<ApkRelease | null>(null);
  const [serverReleases, setServerReleases] = useState<ApkRelease[]>([]);
  const [firestoreReleases, setFirestoreReleases] = useState<ApkRelease[]>([]);

  const isDev = useMemo(() => isDeveloperUser(user), [user]);
  const t = UI_COPY[lang];
  const isAr = lang === 'ar';

  useEffect(() => {
    document.documentElement.lang = lang;
    document.documentElement.dir = lang === 'ar' ? 'rtl' : 'ltr';
  }, [lang]);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
  }, [theme]);

  useEffect(() => {
    const onPopState = () => {
      setView(viewFromPathname(window.location.pathname));
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  // Public server / static APK metadata fetch (works with or without login)
  useEffect(() => {
    let active = true;
    async function loadPublicReleases() {
      try {
        const res = await fetch('/api/apk/releases');
        if (res.ok) {
          const data = await res.json();
          if (active && Array.isArray(data.releases) && data.releases.length > 0) {
            setServerReleases(data.releases);
            setServerLatestRelease(data.releases[0]);
            return;
          }
        }
      } catch {
        // Fallback to static JSON hosted in Firebase Hosting
      }
      try {
        const res = await fetch('/downloads/latest.json');
        if (res.ok) {
          const latest = (await res.json()) as ApkRelease;
          if (active && latest?.versionName) {
            setServerLatestRelease(latest);
            setServerReleases([latest]);
          }
        }
      } catch {
        // Offline / error fallback handled cleanly
      }
    }
    loadPublicReleases();
    return () => {
      active = false;
    };
  }, []);

  // Public Firestore listeners (site_content + apk_releases + app_config/apk_release)
  useEffect(() => {
    const unsubSite = onSnapshot(
      doc(db, 'app_config', 'site_content'),
      (snap) => {
        if (!snap.exists()) return;
        const x = snap.data();
        setSiteContent((prev) => ({
          heroTitleAr: String(x.heroTitleAr || prev.heroTitleAr),
          heroTitleEn: String(x.heroTitleEn || prev.heroTitleEn),
          heroSubtitleAr: String(x.heroSubtitleAr || prev.heroSubtitleAr),
          heroSubtitleEn: String(x.heroSubtitleEn || prev.heroSubtitleEn),
          aboutAppAr: String(x.aboutAppAr || prev.aboutAppAr),
          aboutAppEn: String(x.aboutAppEn || prev.aboutAppEn),
          supportEmail: String(x.supportEmail || prev.supportEmail),
          faqs: Array.isArray(x.faqs) && x.faqs.length > 0 ? x.faqs : prev.faqs,
        }));
      },
      () => {}
    );

    const unsubReleases = onSnapshot(
      query(collection(db, 'apk_releases'), orderBy('versionCode', 'desc')),
      (snap) => {
        if (snap.empty) return;
        setFirestoreReleases(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              versionName: String(x.versionName || '1.0'),
              versionCode: Number(x.versionCode || 1),
              packageName: String(x.packageName || 'com.aistudio.thawraplus.syqrmz'),
              fileName: String(x.fileName || 'thawra-plus-v1.0.apk'),
              fileSizeBytes: Number(x.fileSizeBytes || 0),
              fileSizeReadable: String(x.fileSizeReadable || '33.4 MB'),
              sha256: String(x.sha256 || ''),
              downloadUrl: String(x.downloadUrl || '/downloads/thawra-plus-v1.0.apk'),
              releaseNotesAr: String(x.releaseNotesAr || ''),
              releaseNotesEn: String(x.releaseNotesEn || ''),
              minAndroidVersion: String(x.minAndroidVersion || 'Android 8.0+'),
              updatedAt: toMillis(x.updatedAt) ?? String(x.updatedAt || ''),
              isLatest: Boolean(x.isLatest),
            };
          })
        );
      },
      () => {}
    );

    return () => {
      unsubSite();
      unsubReleases();
    };
  }, []);

  // Auth listener + Authenticated Firestore sync
  useEffect(() => {
    const unsubAuth = onAuthStateChanged(auth, async (nextUser) => {
      setUser(nextUser);
      if (!nextUser) {
        setAccount(null);
        setSubscription(null);
        setServerTimeSynced(false);
        return;
      }
      try {
        await ensureUserProfileInitialized(nextUser);
        const srvMs = await syncServerTimeMillis(nextUser.uid);
        setServerNowMs(srvMs);
        setServerTimeSynced(true);
      } catch {
        // Non-blocking
      }
    });
    return () => unsubAuth();
  }, []);

  useEffect(() => {
    if (!user) return;

    const unsubAcc = onSnapshot(doc(db, 'users', user.uid), (snap) => {
      if (!snap.exists()) return;
      const x = snap.data();
      setAccount({
        userId: String(x.userId || user.uid),
        displayName: String(x.displayName || ''),
        email: String(x.email || ''),
        phoneNumber: String(x.phoneNumber || ''),
        termsAccepted: Boolean(x.termsAccepted),
        photoUrl: String(x.photoUrl || ''),
        governorate: String(x.governorate || ''),
        membershipCode: String(x.membershipCode || ''),
        bio: String(x.bio || ''),
      });
    });

    const unsubSub = onSnapshot(doc(db, 'subscriptions', user.uid), (snap) => {
      if (!snap.exists()) {
        setSubscription(null);
        return;
      }
      const x = snap.data();
      setSubscription({
        userId: String(x.userId || user.uid),
        userName: String(x.userName || ''),
        userEmail: String(x.userEmail || ''),
        planType: (x.planType || 'FREE') as UserSubscription['planType'],
        status: (x.status || 'NONE') as UserSubscription['status'],
        startAt: toMillis(x.startAt) ?? undefined,
        endAt: toMillis(x.endAt) ?? undefined,
      });
    });

    const unsubTrial = onSnapshot(doc(db, 'app_config', 'platform_settings'), (snap) => {
      if (!snap.exists()) return;
      const x = snap.data();
      setTrialConfig({
        trialEnabled: Boolean(x.trialEnabled ?? true),
        trialDurationDays: Number(x.trialDurationDays || 30),
        trialStartAt: toMillis(x.trialStartAt),
        trialEndAt: toMillis(x.trialEndAt),
      });
    });

    const unsubPay = onSnapshot(doc(db, 'app_config', 'payment_settings'), (snap) => {
      if (!snap.exists()) return;
      const x = snap.data();
      setPaymentConfig({
        ...DEFAULT_PAYMENT_CONFIG,
        weeklyPriceSyp: Number(x.weeklyPriceSyp || 100),
        monthlyPriceSyp: Number(x.monthlyPriceSyp || 500),
        yearlyPriceSyp: Number(x.yearlyPriceSyp || 2000),
        shamCashEnabled: Boolean(x.shamCashEnabled ?? true),
        shamCashNumber: String(x.shamCashNumber || ''),
        shamCashInstructions: String(x.shamCashInstructions || DEFAULT_PAYMENT_CONFIG.shamCashInstructions),
        syriatelCashEnabled: Boolean(x.syriatelCashEnabled ?? true),
        syriatelCashNumber: String(x.syriatelCashNumber || ''),
        syriatelCashInstructions: String(x.syriatelCashInstructions || DEFAULT_PAYMENT_CONFIG.syriatelCashInstructions),
        mtnCashEnabled: Boolean(x.mtnCashEnabled ?? true),
        mtnCashNumber: String(x.mtnCashNumber || ''),
        mtnCashInstructions: String(x.mtnCashInstructions || DEFAULT_PAYMENT_CONFIG.mtnCashInstructions),
      });
    });

    const unsubAi = onSnapshot(doc(db, 'app_config', 'ai_models'), (snap) => {
      if (!snap.exists()) return;
      const x = snap.data();
      setAiConfig({
        ...DEFAULT_AI_CONFIG,
        freeModelId: String(x.freeModelId || DEFAULT_AI_CONFIG.freeModelId),
        proModelId: String(x.proModelId || DEFAULT_AI_CONFIG.proModelId),
        plusModelId: String(x.plusModelId || DEFAULT_AI_CONFIG.plusModelId),
        freeEnabled: Boolean(x.freeEnabled ?? true),
        proEnabled: Boolean(x.proEnabled ?? true),
        plusEnabled: Boolean(x.plusEnabled ?? true),
        dailyFreeLimit: Number(x.dailyFreeLimit || 50),
        dailyProLimit: Number(x.dailyProLimit || 120),
        dailyPlusLimit: Number(x.dailyPlusLimit || 200),
      });
    });

    return () => {
      unsubAcc();
      unsubSub();
      unsubTrial();
      unsubPay();
      unsubAi();
    };
  }, [user]);

  const access = useMemo(
    () => evaluateAccess(serverNowMs, isDev, trialConfig, subscription, serverTimeSynced),
    [serverNowMs, isDev, trialConfig, subscription, serverTimeSynced]
  );

  const mergedReleases = useMemo(() => {
    if (firestoreReleases.length > 0) return firestoreReleases;
    return serverReleases;
  }, [firestoreReleases, serverReleases]);

  const latestRelease = mergedReleases[0] || serverLatestRelease;

  const navigateTo = (nextView: AppView) => {
    let targetView = nextView;
    if (nextView === 'developer' && user && !isDev) {
      targetView = 'home';
    }
    if (nextView === 'dashboard' && !user) {
      targetView = 'auth';
    }
    setView(targetView);
    setMobileMenuOpen(false);
    const nextPath = pathnameForView(targetView);
    if (typeof window !== 'undefined' && window.location.pathname !== nextPath) {
      window.history.pushState({}, '', nextPath);
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <div>
      <div className="flag-stripe" />
      <header className="navbar">
        <div className="container navbar-inner">
          <button
            type="button"
            className="brand-link"
            style={{ background: 'none', border: 0, cursor: 'pointer', fontFamily: 'inherit', color: 'inherit' }}
            onClick={() => navigateTo('home')}
          >
            <img src="/assets/ic_thawra_logo.jpg" alt="تورة AI" className="brand-logo" />
            <div style={{ textAlign: 'start' }}>
              <div style={{ fontSize: '1.05rem', lineHeight: 1.1 }}>{t.appName}</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--sy-green)', fontWeight: 800 }}>
                {t.appSub}
              </div>
            </div>
            <SyrianFlag width={30} height={20} />
          </button>

          <nav className={`nav-links ${mobileMenuOpen ? 'open' : ''}`}>
            <button type="button" className={`nav-btn ${view === 'home' ? 'active' : ''}`} onClick={() => navigateTo('home')}>
              <Home size={16} />
              {t.navHome}
            </button>
            <button type="button" className={`nav-btn ${view === 'download' ? 'active' : ''}`} onClick={() => navigateTo('download')}>
              <Download size={16} />
              {t.navDownload}
            </button>
            <button type="button" className={`nav-btn ${view === 'subscriptions' ? 'active' : ''}`} onClick={() => navigateTo('subscriptions')}>
              <CreditCard size={16} />
              {t.navPlans}
            </button>

            {user ? (
              <button type="button" className={`nav-btn ${view === 'dashboard' ? 'active' : ''}`} onClick={() => navigateTo('dashboard')}>
                <LayoutDashboard size={16} />
                {t.navDashboard}
              </button>
            ) : (
              <button type="button" className={`nav-btn ${view === 'auth' ? 'active' : ''}`} onClick={() => navigateTo('auth')}>
                <LogIn size={16} />
                {t.navAuth}
              </button>
            )}

            {isDev && (
              <button type="button" className={`nav-btn ${view === 'developer' ? 'active' : ''}`} onClick={() => navigateTo('developer')}>
                <Shield size={16} />
                {t.navDeveloper}
              </button>
            )}
          </nav>

          <div className="nav-actions">
            <button
              type="button"
              className="btn-icon"
              title={isAr ? 'تبديل اللغة' : 'Switch Language'}
              onClick={() => setLang((l) => (l === 'ar' ? 'en' : 'ar'))}
            >
              <Globe2 size={18} />
            </button>
            <button
              type="button"
              className="btn-icon"
              title={isAr ? 'الوضع الليلي/النهاري' : 'Toggle Theme'}
              onClick={() => setTheme((m) => (m === 'light' ? 'dark' : 'light'))}
            >
              {theme === 'light' ? <Moon size={18} /> : <Sun size={18} />}
            </button>
            <button
              type="button"
              className="btn-icon mobile-toggle"
              aria-label="Menu"
              onClick={() => setMobileMenuOpen((v) => !v)}
            >
              {mobileMenuOpen ? <X size={19} /> : <Menu size={19} />}
            </button>
          </div>
        </div>
      </header>

      <main style={{ minHeight: 'calc(100vh - 180px)' }}>
        {view === 'home' && (
          <HomeAndApkSection
            lang={lang}
            isSignedIn={Boolean(user)}
            siteContent={siteContent}
            aiConfig={aiConfig}
            latestRelease={latestRelease}
            releases={mergedReleases}
            onNavigate={navigateTo}
          />
        )}

        {view === 'download' && (
          <HomeAndApkSection
            lang={lang}
            isSignedIn={Boolean(user)}
            siteContent={siteContent}
            aiConfig={aiConfig}
            latestRelease={latestRelease}
            releases={mergedReleases}
            onNavigate={navigateTo}
            focusDownload
          />
        )}

        {view === 'subscriptions' && (
          <SubscriptionsSection
            lang={lang}
            user={user}
            account={account}
            access={access}
            paymentConfig={paymentConfig}
            onNavigate={navigateTo}
          />
        )}

        {(view === 'auth' || ((view === 'dashboard' || view === 'developer') && !user)) && (
          <AuthSection
            lang={lang}
            onSuccess={() => {
              if (view === 'developer') return;
              navigateTo('dashboard');
            }}
          />
        )}

        {((view === 'dashboard' && user) || (view === 'developer' && user && !isDev)) && (
          <UserDashboard
            lang={lang}
            user={user}
            account={account}
            access={access}
            aiConfig={aiConfig}
            onNavigate={navigateTo}
          />
        )}

        {view === 'developer' && user && isDev && (
          <DeveloperDashboard
            lang={lang}
            user={user}
            trialConfig={trialConfig}
            paymentConfig={paymentConfig}
            aiConfig={aiConfig}
            siteContent={siteContent}
            releases={mergedReleases}
          />
        )}
      </main>

      <footer
        style={{
          borderTop: '1px solid var(--border-color)',
          background: 'var(--bg-card)',
          padding: '2rem 0',
          marginTop: '3rem',
        }}
      >
        <div className="container" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem' }}>
            <SyrianFlag width={30} height={20} />
            <strong>تورة AI</strong>
            <span style={{ color: 'var(--text-secondary)', fontSize: '0.88rem' }}>
              © {new Date().getFullYear()}
            </span>
          </div>
          <div style={{ fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
            {isAr
              ? `بريد الدعم الرسمي: ${siteContent.supportEmail} · متزامن مع تطبيق الأندرويد`
              : `Official Support: ${siteContent.supportEmail} · Synced with Android App`}
          </div>
        </div>
      </footer>
    </div>
  );
}
export default App;
