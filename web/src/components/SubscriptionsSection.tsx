import React, { useState } from 'react';
import { doc, serverTimestamp, setDoc } from 'firebase/firestore';
import { User } from 'firebase/auth';
import {
  CheckCircle2,
  Copy,
  CreditCard,
  ImagePlus,
  Lock,
  Send,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import {
  AccessResolution,
  AppView,
  Lang,
  PaymentGatewayConfig,
  PaymentMethodId,
  SubscriptionPlanId,
  UserAccount,
} from '../types';
import { compressProofImage, db, formatShortDate, recordSystemError } from '../lib/firebase';

interface SubscriptionsSectionProps {
  lang: Lang;
  user: User | null;
  account: UserAccount | null;
  access: AccessResolution;
  paymentConfig: PaymentGatewayConfig;
  onNavigate: (view: AppView) => void;
}

export const SubscriptionsSection: React.FC<SubscriptionsSectionProps> = ({
  lang,
  user,
  account,
  access,
  paymentConfig,
  onNavigate,
}) => {
  const isAr = lang === 'ar';
  const [selectedPlan, setSelectedPlan] = useState<SubscriptionPlanId>('MONTHLY');
  const [selectedMethod, setSelectedMethod] = useState<PaymentMethodId>('SHAM_CASH');
  const [txRef, setTxRef] = useState('');
  const [proofBase64, setProofBase64] = useState('');
  const [proofName, setProofName] = useState('');
  const [busy, setBusy] = useState(false);
  const [copiedWallet, setCopiedWallet] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [successCode, setSuccessCode] = useState('');

  const plans: {
    id: SubscriptionPlanId;
    titleAr: string;
    titleEn: string;
    durationAr: string;
    durationEn: string;
    price: number;
    popular?: boolean;
  }[] = [
    {
      id: 'WEEKLY',
      titleAr: 'الباقة الأسبوعية',
      titleEn: 'Weekly Plan',
      durationAr: '7 أيام كاملة',
      durationEn: '7 Days',
      price: paymentConfig.weeklyPriceSyp || 100,
    },
    {
      id: 'MONTHLY',
      titleAr: 'الباقة الشهرية',
      titleEn: 'Monthly Plan',
      durationAr: '30 يومًا كاملة',
      durationEn: '30 Days',
      price: paymentConfig.monthlyPriceSyp || 500,
      popular: true,
    },
    {
      id: 'YEARLY',
      titleAr: 'الباقة السنوية',
      titleEn: 'Yearly Plan',
      durationAr: '365 يومًا كاملة',
      durationEn: '365 Days',
      price: paymentConfig.yearlyPriceSyp || 2000,
    },
  ];

  const gateways: {
    id: PaymentMethodId;
    titleAr: string;
    titleEn: string;
    enabled: boolean;
    number: string;
    instructions: string;
  }[] = [
    {
      id: 'SHAM_CASH',
      titleAr: 'شام كاش',
      titleEn: 'Sham Cash',
      enabled: paymentConfig.shamCashEnabled,
      number: paymentConfig.shamCashNumber,
      instructions: paymentConfig.shamCashInstructions,
    },
    {
      id: 'SYRIATEL_CASH',
      titleAr: 'سيريتل كاش',
      titleEn: 'Syriatel Cash',
      enabled: paymentConfig.syriatelCashEnabled,
      number: paymentConfig.syriatelCashNumber,
      instructions: paymentConfig.syriatelCashInstructions,
    },
    {
      id: 'MTN_CASH',
      titleAr: 'MTN كاش',
      titleEn: 'MTN Cash',
      enabled: paymentConfig.mtnCashEnabled,
      number: paymentConfig.mtnCashNumber,
      instructions: paymentConfig.mtnCashInstructions,
    },
  ];

  const activePlanObj = plans.find((p) => p.id === selectedPlan) || plans[1];
  const activeGateway = gateways.find((g) => g.id === selectedMethod) || gateways[0];

  const handleFileChange = async (e: React.ChangeEvent<HTMLInputElement>) => {
    setErrorMsg('');
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setErrorMsg(isAr ? 'يرجى اختيار صورة إيصال صالحة.' : 'Please select a valid image file.');
      return;
    }
    try {
      const compressed = await compressProofImage(file);
      setProofBase64(compressed);
      setProofName(file.name);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to process image.');
    }
  };

  const submitPaymentRequest = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setSuccessCode('');
    if (!user) {
      onNavigate('auth');
      return;
    }
    if (!activeGateway.enabled) {
      setErrorMsg(isAr ? 'وسيلة الدفع المختارة معطّلة حاليًا.' : 'Selected gateway is currently disabled.');
      return;
    }
    const cleanRef = txRef.trim();
    if (cleanRef.length < 3) {
      setErrorMsg(
        isAr
          ? 'يرجى إدخال رقم عملية التحويل (3 أحرف على الأقل).'
          : 'Please enter a valid transaction reference (min 3 characters).'
      );
      return;
    }

    setBusy(true);
    try {
      const requestId = `req_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
      const randNum = Math.floor(100000 + Math.random() * 900000);
      const requestCode = `THW-PAY-${randNum}`;
      const userName = (account?.displayName || user.displayName || 'مستخدم تورة AI').slice(0, 80);
      const userEmail = (account?.email || user.email || '').slice(0, 120);
      const amountSyp = Math.max(1, Math.round(Number(activePlanObj.price)));

      const payload: Record<string, unknown> = {
        requestCode,
        userId: user.uid,
        userName,
        userEmail,
        paymentMethod: activeGateway.id,
        planDuration: activePlanObj.id,
        amountSyp,
        transactionRef: cleanRef.slice(0, 100),
        status: 'PENDING',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (proofBase64) {
        payload.proofImageBase64 = proofBase64.slice(0, 340000);
      }

      await setDoc(doc(db, 'subscription_requests', requestId), payload);

      // Emit Developer Notification (must match firestore.rules exactly)
      try {
        const notifId = `notif_${crypto.randomUUID().replace(/-/g, '').slice(0, 16)}`;
        await setDoc(doc(db, 'developer_notifications', notifId), {
          type: 'NEW_PAYMENT',
          userId: user.uid,
          userName,
          userEmail,
          paymentMethod: activeGateway.id,
          amountSyp,
          planDuration: activePlanObj.id,
          requestCode,
          message: `طلب دفع جديد من الموقع (${requestCode}): ${userName} · ${amountSyp} ل.س (${activeGateway.titleAr})`,
          read: false,
          createdAt: serverTimestamp(),
        });
      } catch {
        // Non-blocking notification failure
      }

      setSuccessCode(requestCode);
      setTxRef('');
      setProofBase64('');
      setProofName('');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Payment submission failed.';
      setErrorMsg(msg);
      await recordSystemError('SubscriptionsSection.submitPaymentRequest', msg);
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="section container" id="subscriptions">
      <div className="section-header">
        <span className="badge badge-green">
          <Sparkles size={14} />
          {isAr ? 'بالليرة السورية الجديدة · اشتراك واحد لجميع الميزات' : 'New SYP · Single Unified Subscription'}
        </span>
        <h2>{isAr ? 'الباقات والاشتراكات' : 'Subscriptions & SYP Payments'}</h2>
        <p>
          {isAr
            ? 'اشتراك واحد يفتح نموذجي THAWRA PRO وTHAWRA PLUS مع جميع أدوات الصور والملفات في التطبيق والموقع.'
            : 'One active subscription unlocks both THAWRA PRO and THAWRA PLUS across Android and Web.'}
        </p>
      </div>

      {user && (
        <div className={`alert ${access.hasPaidModelsAccess ? 'alert-success' : 'alert-info'}`}>
          <ShieldCheck size={20} style={{ flexShrink: 0, marginTop: 2 }} />
          <div>
            <strong>
              {access.isDeveloper
                ? isAr ? 'حساب المطور (صلاحية كاملة)' : 'Developer Account (Full Access)'
                : access.hasActivePaidSubscription
                  ? isAr
                    ? `اشتراكك فعّال (${access.activePlan}) — متبقي ${access.subscriptionDaysRemaining} يوم`
                    : `Active Subscription (${access.activePlan}) — ${access.subscriptionDaysRemaining} days left`
                  : access.isInGlobalTrial
                    ? isAr
                      ? `الفترة التجريبية الشاملة (30 يومًا) نشطة — متبقي ${access.trialDaysRemaining} يوم`
                      : `30-Day Global Launch Trial Active — ${access.trialDaysRemaining} days left`
                    : isAr
                      ? 'حسابك حاليًا على الباقة المجانية (THAWRA)'
                      : 'Currently on Free Tier (THAWRA)'}
            </strong>
            {access.expiresAtMillis && (
              <div style={{ fontSize: '0.85rem', opacity: 0.9 }}>
                {isAr ? 'تاريخ الانتهاء الموثق:' : 'Server-verified expiry:'}{' '}
                {formatShortDate(access.expiresAtMillis, lang)}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Plan Cards */}
      <div className="grid-3" style={{ marginBottom: '2rem' }}>
        {plans.map((p) => {
          const isSelected = selectedPlan === p.id;
          return (
            <button
              key={p.id}
              type="button"
              className="card"
              onClick={() => setSelectedPlan(p.id)}
              style={{
                textAlign: 'start',
                cursor: 'pointer',
                borderWidth: isSelected ? 2 : 1,
                borderColor: isSelected ? 'var(--sy-green)' : 'var(--border-color)',
                background: isSelected ? 'var(--sy-green-soft)' : 'var(--bg-card)',
                fontFamily: 'inherit',
                color: 'var(--text-primary)',
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontWeight: 900, fontSize: '1.15rem' }}>
                  {isAr ? p.titleAr : p.titleEn}
                </span>
                {p.popular && (
                  <span className="badge badge-red">{isAr ? 'الأكثر طلبًا' : 'Popular'}</span>
                )}
              </div>
              <div style={{ fontSize: '2rem', fontWeight: 900, color: 'var(--sy-green)', margin: '0.6rem 0' }}>
                {p.price} <span style={{ fontSize: '1rem' }}>{isAr ? 'ل.س' : 'SYP'}</span>
              </div>
              <div style={{ fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
                {isAr ? p.durationAr : p.durationEn} · THAWRA PRO + THAWRA PLUS
              </div>
            </button>
          );
        })}
      </div>

      {/* Payment Checkout Form */}
      <div className="card">
        <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
          <CreditCard size={20} color="var(--sy-green)" />
          {isAr
            ? `تقديم طلب دفع — ${activePlanObj.titleAr} (${activePlanObj.price} ل.س)`
            : `Submit Payment — ${activePlanObj.titleEn} (${activePlanObj.price} SYP)`}
        </h3>

        <div className="tabs">
          {gateways.map((g) => (
            <button
              key={g.id}
              type="button"
              className={`tab-pill ${selectedMethod === g.id ? 'active' : ''}`}
              disabled={!g.enabled}
              onClick={() => setSelectedMethod(g.id)}
            >
              {isAr ? g.titleAr : g.titleEn}
              {!g.enabled && (isAr ? ' (معطّل)' : ' (Off)')}
            </button>
          ))}
        </div>

        <div className="alert alert-info" style={{ flexDirection: 'column', gap: '0.5rem' }}>
          <div style={{ fontWeight: 800 }}>
            {isAr ? `تعليمات الدفع عبر ${activeGateway.titleAr}:` : `${activeGateway.titleEn} Instructions:`}
          </div>
          <div style={{ fontSize: '0.92rem' }}>{activeGateway.instructions}</div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem', flexWrap: 'wrap' }}>
            <span>{isAr ? 'رقم / عنوان التحويل:' : 'Target Wallet / Number:'}</span>
            <strong className="mono" style={{ fontSize: '1.05rem', color: 'var(--sy-green)' }}>
              {activeGateway.number || (isAr ? 'يُضبط من لوحة المطور' : 'Configured by developer')}
            </strong>
            {activeGateway.number && (
              <button
                type="button"
                className="btn-outline"
                style={{ padding: '0.25rem 0.6rem', borderRadius: 8, fontSize: '0.8rem' }}
                onClick={async () => {
                  await navigator.clipboard.writeText(activeGateway.number);
                  setCopiedWallet(true);
                  setTimeout(() => setCopiedWallet(false), 2000);
                }}
              >
                <Copy size={13} />
                {copiedWallet ? (isAr ? 'نُسخ' : 'Copied') : isAr ? 'نسخ' : 'Copy'}
              </button>
            )}
          </div>
        </div>

        {errorMsg && <div className="alert alert-error">{errorMsg}</div>}
        {successCode && (
          <div className="alert alert-success">
            <CheckCircle2 size={20} style={{ flexShrink: 0 }} />
            <div>
              <strong>
                {isAr
                  ? `تم استلام طلب الدفع برقم (${successCode}) وحالته الآن: قيد المراجعة.`
                  : `Payment request ${successCode} submitted and marked Pending Review.`}
              </strong>
              <div style={{ fontSize: '0.88rem' }}>
                {isAr
                  ? 'سيتم تفعيل اشتراكك فور اعتماد المطوّر وسيظهر مباشرة في التطبيق والموقع.'
                  : 'Your subscription activates immediately upon developer approval.'}
              </div>
            </div>
          </div>
        )}

        {!user ? (
          <div style={{ textAlign: 'center', padding: '1rem 0' }}>
            <p style={{ color: 'var(--text-secondary)' }}>
              {isAr
                ? 'سجّل الدخول بحسابك لربط طلب الاشتراك وتفعيله على هاتفك ومتصفحك.'
                : 'Sign in first to link your payment request to your account.'}
            </p>
            <button type="button" className="btn btn-primary" onClick={() => onNavigate('auth')}>
              <Lock size={17} />
              {isAr ? 'تسجيل الدخول لإرسال الطلب' : 'Sign In to Submit'}
            </button>
          </div>
        ) : (
          <form onSubmit={submitPaymentRequest}>
            <div className="grid-2">
              <div className="field">
                <label>{isAr ? 'رقم عملية التحويل / المرجع *' : 'Transaction Reference *'}</label>
                <input
                  className="input mono"
                  required
                  value={txRef}
                  onChange={(e) => setTxRef(e.target.value)}
                  placeholder={isAr ? 'مثال: 94827104' : 'e.g. 94827104'}
                />
              </div>

              <div className="field">
                <label>{isAr ? 'صورة إثبات التحويل (اختياري / يُفضل إرفاقها)' : 'Receipt Screenshot'}</label>
                <label className="btn btn-outline" style={{ justifyContent: 'flex-start' }}>
                  <ImagePlus size={18} />
                  <span>{proofName || (isAr ? 'اختر صورة الإيصال...' : 'Choose receipt image...')}</span>
                  <input
                    type="file"
                    accept="image/*"
                    style={{ display: 'none' }}
                    onChange={handleFileChange}
                  />
                </label>
              </div>
            </div>

            <button type="submit" className="btn btn-primary" disabled={busy}>
              <Send size={17} />
              {busy
                ? isAr ? 'جاري الإرسال...' : 'Submitting...'
                : isAr ? 'إرسال طلب الدفع للمراجعة' : 'Submit Payment Request'}
            </button>
          </form>
        )}
      </div>
    </section>
  );
};
