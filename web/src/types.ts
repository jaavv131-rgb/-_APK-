export type Lang = 'ar' | 'en';
export type ThemeMode = 'light' | 'dark';
export type AppView = 'home' | 'download' | 'subscriptions' | 'auth' | 'dashboard' | 'developer';

export type SubscriptionPlanId = 'WEEKLY' | 'MONTHLY' | 'YEARLY';
export type PaymentMethodId = 'SHAM_CASH' | 'SYRIATEL_CASH' | 'MTN_CASH';
export type PaymentRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED';

export interface UserAccount {
  userId: string;
  displayName: string;
  email: string;
  phoneNumber: string;
  termsAccepted: boolean;
  photoUrl: string;
  governorate: string;
  membershipCode: string;
  bio: string;
  createdAt?: number;
  updatedAt?: number;
}

export interface PlatformTrialConfig {
  trialEnabled: boolean;
  trialDurationDays: number;
  trialStartAt?: number | null;
  trialEndAt?: number | null;
  updatedAt?: number;
}

export interface PaymentGatewayConfig {
  weeklyPriceSyp: number;
  monthlyPriceSyp: number;
  yearlyPriceSyp: number;
  shamCashEnabled: boolean;
  shamCashNumber: string;
  shamCashInstructions: string;
  syriatelCashEnabled: boolean;
  syriatelCashNumber: string;
  syriatelCashInstructions: string;
  mtnCashEnabled: boolean;
  mtnCashNumber: string;
  mtnCashInstructions: string;
}

export interface AiModelsPlatformConfig {
  freeModelId: string;
  proModelId: string;
  plusModelId: string;
  freeEnabled: boolean;
  proEnabled: boolean;
  plusEnabled: boolean;
  dailyFreeLimit: number;
  dailyProLimit: number;
  dailyPlusLimit: number;
}

export interface UserSubscription {
  userId: string;
  userName: string;
  userEmail: string;
  planType: 'FREE' | SubscriptionPlanId;
  status: 'ACTIVE' | 'EXPIRED' | 'REVOKED' | 'NONE';
  sourceRequestId?: string;
  grantedBy?: string;
  startAt?: number;
  endAt?: number;
  updatedAt?: number;
}

export interface SubscriptionRequest {
  id: string;
  requestCode: string;
  userId: string;
  userName: string;
  userEmail: string;
  paymentMethod: PaymentMethodId;
  planDuration: SubscriptionPlanId;
  amountSyp: number;
  transactionRef: string;
  proofImageBase64?: string;
  status: PaymentRequestStatus;
  reviewNote?: string;
  reviewedBy?: string;
  createdAt?: number;
  updatedAt?: number;
}

export interface SubscriptionHistoryEntry {
  id: string;
  userId: string;
  planDuration: string;
  amountSyp: number;
  paymentMethod: string;
  status: string;
  note: string;
  createdAt?: number;
}

export interface DeveloperNotification {
  id: string;
  type: string;
  userId: string;
  userName: string;
  userEmail?: string;
  paymentMethod?: string;
  amountSyp?: number;
  planDuration?: string;
  requestCode?: string;
  message: string;
  read: boolean;
  createdAt?: number;
}

export interface UserNotification {
  id: string;
  targetUserId: string;
  title: string;
  message: string;
  type: 'INFO' | 'UPDATE' | 'SUBSCRIPTION' | 'WARNING';
  createdBy?: string;
  createdAt?: number;
}

export interface SupportTicket {
  id: string;
  ticketNumber: string;
  userId: string;
  userName: string;
  userEmail?: string;
  title: string;
  description: string;
  status: 'OPEN' | 'IN_PROGRESS' | 'RESOLVED';
  repliesCount: number;
  lastReplyPreview?: string;
  createdAt?: number;
  updatedAt?: number;
}

export interface SupportReply {
  id: string;
  ticketId: string;
  ticketOwnerId: string;
  senderId: string;
  senderName: string;
  senderRole: 'USER' | 'SUPPORT';
  message: string;
  createdAt?: number;
}

export interface ApkRelease {
  id: string;
  versionName: string;
  versionCode: number;
  packageName?: string;
  fileName: string;
  fileSizeBytes: number;
  fileSizeReadable: string;
  sha256: string;
  downloadUrl: string;
  releaseNotesAr: string;
  releaseNotesEn: string;
  minAndroidVersion?: string;
  updatedAt: string | number;
  isLatest?: boolean;
}

export interface FaqItem {
  questionAr: string;
  answerAr: string;
  questionEn: string;
  answerEn: string;
}

export interface SiteContentConfig {
  heroTitleAr: string;
  heroTitleEn: string;
  heroSubtitleAr: string;
  heroSubtitleEn: string;
  aboutAppAr: string;
  aboutAppEn: string;
  supportEmail: string;
  faqs: FaqItem[];
}

export interface SystemErrorLog {
  id: string;
  userId?: string;
  userEmail?: string;
  source?: string;
  message: string;
  createdAt?: number;
}

export interface AdminAuditLog {
  id: string;
  actorEmail: string;
  action: string;
  targetId: string;
  details: string;
  createdAt?: number;
}

export interface AccessResolution {
  hasPaidModelsAccess: boolean;
  isInGlobalTrial: boolean;
  hasActivePaidSubscription: boolean;
  activePlan: SubscriptionPlanId | null;
  subscriptionExpired: boolean;
  trialDaysRemaining: number;
  subscriptionDaysRemaining: number;
  expiresAtMillis: number | null;
  isDeveloper: boolean;
  serverTimeSynced: boolean;
}
