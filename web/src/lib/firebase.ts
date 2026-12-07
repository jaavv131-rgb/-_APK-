import { initializeApp, getApps } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  User,
} from 'firebase/auth';
import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  collection,
  serverTimestamp,
  Timestamp,
} from 'firebase/firestore';
import {
  AccessResolution,
  AiModelsPlatformConfig,
  PaymentGatewayConfig,
  PlatformTrialConfig,
  SubscriptionPlanId,
  UserAccount,
  UserSubscription,
} from '../types';

export const DEVELOPER_ADMIN_EMAIL = 'smadya005@gmail.com';
export const FIRESTORE_DATABASE_ID =
  'ai-studio-android-thawrapl-af3a1b81-1e41-4a51-8074-e6b3e23b433f';

export const DAY_IN_MILLIS = 24 * 60 * 60 * 1000;
export const DEFAULT_LAUNCH_TRIAL_START_MS = 1796515200000;
export const DEFAULT_LAUNCH_TRIAL_DAYS = 30;

// Public Firebase Web client configuration synced with app/google-services.json
const firebaseConfig = {
  apiKey:
    import.meta.env.VITE_FIREBASE_API_KEY ||
    'AIzaSyBYkjYeX9sHwWIk07bE52kmkFNtFLjW0Jw',
  authDomain:
    import.meta.env.VITE_FIREBASE_AUTH_DOMAIN ||
    'gen-lang-client-0754255528.firebaseapp.com',
  projectId:
    import.meta.env.VITE_FIREBASE_PROJECT_ID || 'gen-lang-client-0754255528',
  storageBucket:
    import.meta.env.VITE_FIREBASE_STORAGE_BUCKET ||
    'gen-lang-client-0754255528.firebasestorage.app',
  messagingSenderId:
    import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '1073738242706',
  appId:
    import.meta.env.VITE_FIREBASE_APP_ID ||
    '1:1073738242706:web:thawraplusweb001',
};

export const firebaseApp =
  getApps().length > 0 ? getApps()[0] : initializeApp(firebaseConfig);
export const auth = getAuth(firebaseApp);
export const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

export const db = getFirestore(firebaseApp, FIRESTORE_DATABASE_ID);

export function isDeveloperUser(user: User | null): boolean {
  if (!user || !user.email) return false;
  return (
    user.email.trim().toLowerCase() === DEVELOPER_ADMIN_EMAIL &&
    user.emailVerified === true
  );
}

export function generateMembershipCode(uid: string): string {
  const clean = uid.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
  const p1 = clean.slice(0, 4).padEnd(4, 'S');
  const p2 = clean.slice(-4).padStart(4, 'Y');
  return `THW-${p1}-${p2}`;
}

export function toMillis(value: unknown): number | null {
  if (!value) return null;
  if (typeof value === 'number' && Number.isFinite(value)) return value;
  if (value instanceof Timestamp) return value.toMillis();
  if (
    typeof value === 'object' &&
    value !== null &&
    'toMillis' in value &&
    typeof (value as { toMillis: () => number }).toMillis === 'function'
  ) {
    return (value as { toMillis: () => number }).toMillis();
  }
  if (typeof value === 'string') {
    const parsed = Date.parse(value);
    return Number.isFinite(parsed) ? parsed : null;
  }
  return null;
}

export function isSafeHttpOrLocalUrl(rawUrl: string | undefined | null): boolean {
  if (!rawUrl || typeof rawUrl !== 'string') return false;
  const trimmed = rawUrl.trim();
  if (!trimmed) return false;
  if (trimmed.startsWith('/downloads/') || trimmed.startsWith('/api/apk/download') || trimmed.startsWith('/assets/')) {
    return !trimmed.includes('..');
  }
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch {
    return false;
  }
}

export function isSafeProofImageSrc(raw: string | undefined | null): string | null {
  if (!raw || typeof raw !== 'string') return null;
  const trimmed = raw.trim();
  if (
    trimmed.startsWith('data:image/jpeg;base64,') ||
    trimmed.startsWith('data:image/png;base64,') ||
    trimmed.startsWith('data:image/webp;base64,')
  ) {
    return trimmed;
  }
  if (/^[A-Za-z0-9+/=]+$/.test(trimmed.slice(0, 128)) && trimmed.length > 32) {
    return `data:image/jpeg;base64,${trimmed}`;
  }
  return null;
}

export async function compressProofImage(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error('Failed to read receipt image.'));
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => reject(new Error('Invalid image file.'));
      img.onload = () => {
        const maxDim = 960;
        let width = img.width;
        let height = img.height;
        if (width > maxDim || height > maxDim) {
          const ratio = Math.min(maxDim / width, maxDim / height);
          width = Math.max(1, Math.round(width * ratio));
          height = Math.max(1, Math.round(height * ratio));
        }
        const canvas = document.createElement('canvas');
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          reject(new Error('Canvas context unavailable.'));
          return;
        }
        ctx.drawImage(img, 0, 0, width, height);

        let quality = 0.78;
        let dataUrl = canvas.toDataURL('image/jpeg', quality);
        while (dataUrl.length > 320_000 && quality > 0.35) {
          quality -= 0.12;
          dataUrl = canvas.toDataURL('image/jpeg', quality);
        }
        if (dataUrl.length > 340_000) {
          reject(new Error('الصورة كبيرة جدًا بعد الضغط، يرجى اختيار صورة أصغر.'));
          return;
        }
        resolve(dataUrl);
      };
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
  });
}

export async function ensureUserProfileInitialized(
  user: User,
  overrides?: {
    displayName?: string;
    phoneNumber?: string;
    governorate?: string;
    bio?: string;
    termsAccepted?: boolean;
  }
): Promise<UserAccount> {
  const uid = user.uid;
  const displayName = (
    overrides?.displayName?.trim() ||
    user.displayName?.trim() ||
    user.email?.split('@')[0]?.trim() ||
    'مستخدم تورة AI'
  ).slice(0, 80);

  const rawHandle = displayName
    .toLowerCase()
    .replace(/[^a-z0-9_]/g, '');
  const handle = `@${rawHandle || `user_${uid.slice(0, 6)}`}`.slice(0, 40);
  const photoUrl = (user.photoURL || '').slice(0, 500);
  const email = (user.email || '').slice(0, 120);
  const phoneNumber = (
    overrides?.phoneNumber?.trim() ||
    user.phoneNumber ||
    ''
  ).slice(0, 30);
  const governorate = (overrides?.governorate?.trim() || 'درعا').slice(0, 60);
  const bio = (overrides?.bio || '').slice(0, 240);
  const membershipCode = generateMembershipCode(uid);

  const userRef = doc(db, 'users', uid);
  const userSnap = await getDoc(userRef);

  if (!userSnap.exists()) {
    await setDoc(userRef, {
      userId: uid,
      displayName,
      email,
      phoneNumber,
      termsAccepted: overrides?.termsAccepted ?? true,
      photoUrl,
      governorate,
      membershipCode,
      bio,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    // Notify developer feed on new registration (matching Android)
    const notifId = `notif_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
    try {
      await setDoc(doc(db, 'developer_notifications', notifId), {
        type: 'NEW_USER',
        userId: uid,
        userName: displayName,
        userEmail: email,
        message: `مستخدم جديد سجّل عبر الموقع الرسمي: ${displayName} (${governorate})`,
        read: false,
        createdAt: serverTimestamp(),
      });
    } catch {
      // Non-blocking
    }
  } else if (
    overrides?.displayName ||
    overrides?.phoneNumber ||
    overrides?.governorate ||
    overrides?.bio !== undefined
  ) {
    const patch: Record<string, unknown> = { updatedAt: serverTimestamp() };
    if (overrides?.displayName) patch.displayName = displayName;
    if (overrides?.phoneNumber) patch.phoneNumber = phoneNumber;
    if (overrides?.governorate) patch.governorate = governorate;
    if (overrides?.bio !== undefined) patch.bio = bio;
    await updateDoc(userRef, patch);
  }

  const pubRef = doc(db, 'public_profiles', uid);
  const pubSnap = await getDoc(pubRef);
  if (!pubSnap.exists()) {
    await setDoc(pubRef, {
      userId: uid,
      displayName,
      handle,
      photoUrl,
      bio,
      governorate,
      followersCount: 0,
      followingCount: 0,
      online: true,
      publicDirectory: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } else {
    const pubPatch: Record<string, unknown> = {
      online: true,
      updatedAt: serverTimestamp(),
    };
    if (overrides?.displayName) pubPatch.displayName = displayName;
    if (overrides?.governorate) pubPatch.governorate = governorate;
    if (overrides?.bio !== undefined) pubPatch.bio = bio;
    await updateDoc(pubRef, pubPatch);
  }

  const fresh = await getDoc(userRef);
  const data = fresh.data() || {};
  return {
    userId: String(data.userId || uid),
    displayName: String(data.displayName || displayName),
    email: String(data.email || email),
    phoneNumber: String(data.phoneNumber || phoneNumber),
    termsAccepted: Boolean(data.termsAccepted ?? true),
    photoUrl: String(data.photoUrl || photoUrl),
    governorate: String(data.governorate || governorate),
    membershipCode: String(data.membershipCode || membershipCode),
    bio: String(data.bio || bio),
    createdAt: toMillis(data.createdAt) ?? undefined,
    updatedAt: toMillis(data.updatedAt) ?? undefined,
  };
}

export async function syncServerTimeMillis(uid: string): Promise<number> {
  try {
    const userRef = doc(db, 'users', uid);
    await updateDoc(userRef, { updatedAt: serverTimestamp() });
    const refreshed = await getDoc(userRef);
    const ms = toMillis(refreshed.data()?.updatedAt);
    return ms ?? Date.now();
  } catch {
    return Date.now();
  }
}

export const DEFAULT_TRIAL_CONFIG: PlatformTrialConfig = {
  trialEnabled: true,
  trialDurationDays: DEFAULT_LAUNCH_TRIAL_DAYS,
  trialStartAt: DEFAULT_LAUNCH_TRIAL_START_MS,
  trialEndAt: DEFAULT_LAUNCH_TRIAL_START_MS + DEFAULT_LAUNCH_TRIAL_DAYS * DAY_IN_MILLIS,
};

export const DEFAULT_PAYMENT_CONFIG: PaymentGatewayConfig = {
  weeklyPriceSyp: 100,
  monthlyPriceSyp: 500,
  yearlyPriceSyp: 2000,
  shamCashEnabled: true,
  shamCashNumber: '',
  shamCashInstructions:
    'حوّل المبلغ بالليرة السورية الجديدة إلى حساب شام كاش الموضح، ثم أدخل رقم العملية وأرفق صورة الإيصال.',
  syriatelCashEnabled: true,
  syriatelCashNumber: '',
  syriatelCashInstructions:
    'حوّل المبلغ بالليرة السورية الجديدة عبر سيريتل كاش إلى الرقم الموضح، ثم أدخل رقم العملية وأرفق صورة الإيصال.',
  mtnCashEnabled: true,
  mtnCashNumber: '',
  mtnCashInstructions:
    'حوّل المبلغ بالليرة السورية الجديدة عبر MTN Cash إلى الرقم الموضح، ثم أدخل رقم العملية وأرفق صورة الإيصال.',
};

export const DEFAULT_AI_CONFIG: AiModelsPlatformConfig = {
  freeModelId: 'gemini-3.5-flash-lite',
  proModelId: 'gemini-4-hydrogen',
  plusModelId: 'gemini-4-argon',
  freeEnabled: true,
  proEnabled: true,
  plusEnabled: true,
  dailyFreeLimit: 50,
  dailyProLimit: 120,
  dailyPlusLimit: 200,
};

export function evaluateAccess(
  serverNowMillis: number,
  isDev: boolean,
  trialConfig: PlatformTrialConfig,
  subscription: UserSubscription | null,
  serverTimeSynced: boolean
): AccessResolution {
  const days = Math.max(1, Number(trialConfig.trialDurationDays || DEFAULT_LAUNCH_TRIAL_DAYS));
  const trialStartMs = trialConfig.trialStartAt ?? DEFAULT_LAUNCH_TRIAL_START_MS;
  const trialEndMs =
    trialConfig.trialEndAt ?? trialStartMs + days * DAY_IN_MILLIS;

  const inTrial =
    Boolean(trialConfig.trialEnabled) &&
    serverNowMillis >= trialStartMs &&
    serverNowMillis < trialEndMs;
  const trialDaysRemaining = inTrial
    ? Math.max(1, Math.ceil((trialEndMs - serverNowMillis) / DAY_IN_MILLIS))
    : 0;

  const subEndMs = subscription?.endAt ?? null;
  const parsedPlan: SubscriptionPlanId | null =
    subscription?.planType === 'WEEKLY' ||
    subscription?.planType === 'MONTHLY' ||
    subscription?.planType === 'YEARLY'
      ? subscription.planType
      : null;

  const hasActivePaidSubscription =
    subscription?.status === 'ACTIVE' &&
    parsedPlan !== null &&
    subEndMs !== null &&
    subEndMs > serverNowMillis;

  const subscriptionExpired =
    subscription?.status === 'EXPIRED' ||
    (subscription?.status === 'ACTIVE' && subEndMs !== null && subEndMs <= serverNowMillis);

  const subscriptionDaysRemaining =
    hasActivePaidSubscription && subEndMs
      ? Math.max(1, Math.ceil((subEndMs - serverNowMillis) / DAY_IN_MILLIS))
      : 0;

  const hasPaidModelsAccess = isDev || hasActivePaidSubscription || inTrial;
  const expiresAtMillis = hasActivePaidSubscription
    ? subEndMs
    : inTrial
      ? trialEndMs
      : subEndMs;

  return {
    hasPaidModelsAccess,
    isInGlobalTrial: inTrial,
    hasActivePaidSubscription,
    activePlan: hasActivePaidSubscription ? parsedPlan : null,
    subscriptionExpired: Boolean(subscriptionExpired && !hasActivePaidSubscription),
    trialDaysRemaining,
    subscriptionDaysRemaining,
    expiresAtMillis,
    isDeveloper: isDev,
    serverTimeSynced,
  };
}

export async function recordSystemError(source: string, message: string) {
  const current = auth.currentUser;
  if (!current) return;
  try {
    const id = `err_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
    await setDoc(doc(db, 'system_error_logs', id), {
      userId: current.uid,
      userEmail: (current.email || '').slice(0, 120),
      source: source.slice(0, 80),
      message: message.slice(0, 950),
      createdAt: serverTimestamp(),
    });
  } catch {
    // Do not throw recursively from error logger
  }
}

export function formatShortDate(ms: number | string | null | undefined, lang: 'ar' | 'en'): string {
  if (!ms) return '-';
  const d = typeof ms === 'number' ? new Date(ms) : new Date(ms);
  if (Number.isNaN(d.getTime())) return '-';
  return d.toLocaleDateString(lang === 'ar' ? 'ar-SY' : 'en-US', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  });
}
