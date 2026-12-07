import React, { useEffect, useState } from 'react';
import { User } from 'firebase/auth';
import {
  collection,
  doc,
  limit,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
} from 'firebase/firestore';
import {
  Activity,
  BellRing,
  Check,
  CreditCard,
  Globe,
  MessageSquare,
  PackagePlus,
  Send,
  Settings2,
  ShieldCheck,
  Upload,
  Users,
  X,
} from 'lucide-react';
import {
  AdminAuditLog,
  AiModelsPlatformConfig,
  ApkRelease,
  DeveloperNotification,
  Lang,
  PaymentGatewayConfig,
  PlatformTrialConfig,
  SiteContentConfig,
  SubscriptionPlanId,
  SubscriptionRequest,
  SupportTicket,
  SystemErrorLog,
  UserAccount,
  UserSubscription,
} from '../types';
import {
  DAY_IN_MILLIS,
  db,
  formatShortDate,
  isDeveloperUser,
  isSafeHttpOrLocalUrl,
  isSafeProofImageSrc,
  toMillis,
} from '../lib/firebase';

interface DeveloperDashboardProps {
  lang: Lang;
  user: User;
  trialConfig: PlatformTrialConfig;
  paymentConfig: PaymentGatewayConfig;
  aiConfig: AiModelsPlatformConfig;
  siteContent: SiteContentConfig;
  releases: ApkRelease[];
}

export const DeveloperDashboard: React.FC<DeveloperDashboardProps> = ({
  lang,
  user,
  trialConfig,
  paymentConfig,
  aiConfig,
  siteContent,
  releases,
}) => {
  const isAr = lang === 'ar';
  const [subTab, setSubTab] = useState<'users' | 'payments' | 'config' | 'apk_cms' | 'ops'>('payments');

  const [users, setUsers] = useState<UserAccount[]>([]);
  const [subsMap, setSubsMap] = useState<Record<string, UserSubscription>>({});
  const [requests, setRequests] = useState<SubscriptionRequest[]>([]);
  const [devNotifs, setDevNotifs] = useState<DeveloperNotification[]>([]);
  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [auditLogs, setAuditLogs] = useState<AdminAuditLog[]>([]);
  const [errorLogs, setErrorLogs] = useState<SystemErrorLog[]>([]);

  const [userFilter, setUserFilter] = useState<'ALL' | 'SUBSCRIBED' | 'FREE' | 'EXPIRED'>('ALL');
  const [proofModalSrc, setProofModalSrc] = useState<string | null>(null);
  const [reviewNote, setReviewNote] = useState('');

  // Config drafts
  const [payDraft, setPayDraft] = useState<PaymentGatewayConfig>(paymentConfig);
  const [trialEnabledDraft, setTrialEnabledDraft] = useState(trialConfig.trialEnabled);
  const [trialDaysDraft, setTrialDaysDraft] = useState(trialConfig.trialDurationDays);
  const [aiDraft, setAiDraft] = useState<AiModelsPlatformConfig>(aiConfig);

  // CMS & APK drafts
  const [cmsDraft, setCmsDraft] = useState<SiteContentConfig>(siteContent);
  const [apkFile, setApkFile] = useState<File | null>(null);
  const [apkVersion, setApkVersion] = useState('1.1');
  const [apkCode, setApkCode] = useState('2');
  const [apkExternalUrl, setApkExternalUrl] = useState('');
  const [apkSha256, setApkSha256] = useState('');
  const [apkNotesAr, setApkNotesAr] = useState('تحسينات في الأداء ومزامنة الويب');
  const [apkNotesEn, setApkNotesEn] = useState('Performance improvements and web sync');

  // Send user notification draft
  const [notifTarget, setNotifTarget] = useState('ALL');
  const [notifTitle, setNotifTitle] = useState('');
  const [notifBody, setNotifBody] = useState('');

  // Ticket reply draft
  const [ticketReplyMap, setTicketReplyMap] = useState<Record<string, string>>({});

  const [busy, setBusy] = useState(false);
  const [feedback, setFeedback] = useState('');
  const [errorFeedback, setErrorFeedback] = useState('');

  useEffect(() => setPayDraft(paymentConfig), [paymentConfig]);
  useEffect(() => {
    setTrialEnabledDraft(trialConfig.trialEnabled);
    setTrialDaysDraft(trialConfig.trialDurationDays);
  }, [trialConfig]);
  useEffect(() => setAiDraft(aiConfig), [aiConfig]);
  useEffect(() => setCmsDraft(siteContent), [siteContent]);

  useEffect(() => {
    if (!isDeveloperUser(user)) return;

    const unsubUsers = onSnapshot(
      query(collection(db, 'users'), orderBy('createdAt', 'desc'), limit(200)),
      (snap) => {
        setUsers(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              userId: String(x.userId || d.id),
              displayName: String(x.displayName || ''),
              email: String(x.email || ''),
              phoneNumber: String(x.phoneNumber || ''),
              termsAccepted: Boolean(x.termsAccepted),
              photoUrl: String(x.photoUrl || ''),
              governorate: String(x.governorate || ''),
              membershipCode: String(x.membershipCode || ''),
              bio: String(x.bio || ''),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    const unsubSubs = onSnapshot(collection(db, 'subscriptions'), (snap) => {
      const map: Record<string, UserSubscription> = {};
      snap.docs.forEach((d) => {
        const x = d.data();
        map[d.id] = {
          userId: String(x.userId || d.id),
          userName: String(x.userName || ''),
          userEmail: String(x.userEmail || ''),
          planType: (x.planType || 'FREE') as UserSubscription['planType'],
          status: (x.status || 'NONE') as UserSubscription['status'],
          endAt: toMillis(x.endAt) ?? undefined,
          startAt: toMillis(x.startAt) ?? undefined,
        };
      });
      setSubsMap(map);
    });

    const unsubReqs = onSnapshot(
      query(collection(db, 'subscription_requests'), orderBy('createdAt', 'desc'), limit(150)),
      (snap) => {
        setRequests(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              requestCode: String(x.requestCode || ''),
              userId: String(x.userId || ''),
              userName: String(x.userName || ''),
              userEmail: String(x.userEmail || ''),
              paymentMethod: (x.paymentMethod || 'SHAM_CASH') as SubscriptionRequest['paymentMethod'],
              planDuration: (x.planDuration || 'MONTHLY') as SubscriptionRequest['planDuration'],
              amountSyp: Number(x.amountSyp || 0),
              transactionRef: String(x.transactionRef || ''),
              proofImageBase64: x.proofImageBase64 ? String(x.proofImageBase64) : undefined,
              status: (x.status || 'PENDING') as SubscriptionRequest['status'],
              reviewNote: String(x.reviewNote || ''),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    const unsubDevNotifs = onSnapshot(
      query(collection(db, 'developer_notifications'), orderBy('createdAt', 'desc'), limit(80)),
      (snap) => {
        setDevNotifs(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              type: String(x.type || ''),
              userId: String(x.userId || ''),
              userName: String(x.userName || ''),
              userEmail: String(x.userEmail || ''),
              message: String(x.message || ''),
              read: Boolean(x.read),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    const unsubTickets = onSnapshot(
      query(collection(db, 'support_tickets'), orderBy('updatedAt', 'desc'), limit(80)),
      (snap) => {
        setTickets(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              ticketNumber: String(x.ticketNumber || ''),
              userId: String(x.userId || ''),
              userName: String(x.userName || ''),
              userEmail: String(x.userEmail || ''),
              title: String(x.title || ''),
              description: String(x.description || ''),
              status: (x.status || 'OPEN') as SupportTicket['status'],
              repliesCount: Number(x.repliesCount || 0),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    const unsubAudit = onSnapshot(
      query(collection(db, 'admin_audit_logs'), orderBy('createdAt', 'desc'), limit(50)),
      (snap) => {
        setAuditLogs(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              actorEmail: String(x.actorEmail || ''),
              action: String(x.action || ''),
              targetId: String(x.targetId || ''),
              details: String(x.details || ''),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    const unsubErrors = onSnapshot(
      query(collection(db, 'system_error_logs'), orderBy('createdAt', 'desc'), limit(50)),
      (snap) => {
        setErrorLogs(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              userEmail: String(x.userEmail || ''),
              source: String(x.source || ''),
              message: String(x.message || ''),
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      }
    );

    return () => {
      unsubUsers();
      unsubSubs();
      unsubReqs();
      unsubDevNotifs();
      unsubTickets();
      unsubAudit();
      unsubErrors();
    };
  }, [user]);

  if (!isDeveloperUser(user)) {
    return null;
  }

  const writeAudit = async (action: string, targetId: string, details: string) => {
    const id = `audit_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
    await setDoc(doc(db, 'admin_audit_logs', id), {
      actorEmail: user.email || '',
      action,
      targetId,
      details: details.slice(0, 500),
      createdAt: serverTimestamp(),
    });
  };

  const planDays = (p: SubscriptionPlanId) => (p === 'WEEKLY' ? 7 : p === 'YEARLY' ? 365 : 30);

  const handleGrantSubscription = async (
    targetUid: string,
    targetName: string,
    targetEmail: string,
    plan: SubscriptionPlanId,
    sourceRequestId = ''
  ) => {
    setBusy(true);
    setErrorFeedback('');
    setFeedback('');
    try {
      const existing = subsMap[targetUid];
      const nowMs = Date.now();
      const baseMs = existing?.status === 'ACTIVE' && existing.endAt && existing.endAt > nowMs ? existing.endAt : nowMs;
      const endMs = baseMs + planDays(plan) * DAY_IN_MILLIS;

      await setDoc(doc(db, 'subscriptions', targetUid), {
        userId: targetUid,
        userName: targetName.slice(0, 80),
        userEmail: targetEmail.slice(0, 120),
        planType: plan,
        status: 'ACTIVE',
        sourceRequestId,
        grantedBy: user.email || '',
        startAt: Timestamp.fromMillis(nowMs),
        endAt: Timestamp.fromMillis(endMs),
        updatedAt: serverTimestamp(),
      });

      const histId = `hist_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
      await setDoc(doc(db, 'subscription_history', histId), {
        userId: targetUid,
        planDuration: plan,
        amountSyp: 0,
        paymentMethod: sourceRequestId ? 'REQUEST_APPROVED' : 'ADMIN_GRANT',
        status: 'ACTIVE',
        note: `تفعيل اشتراك ${plan} عبر لوحة المطور`,
        createdAt: serverTimestamp(),
      });

      const notifId = `un_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
      await setDoc(doc(db, 'user_notifications', notifId), {
        targetUserId: targetUid,
        title: 'تم تفعيل اشتراكك في تورة AI',
        message: `أصبح اشتراك ${plan} فعّالاً الآن حتى ${new Date(endMs).toLocaleDateString('ar-SY')}.`,
        type: 'SUBSCRIPTION',
        createdBy: user.email || '',
        createdAt: serverTimestamp(),
      });

      await writeAudit('GRANT_SUBSCRIPTION', targetUid, `Plan=${plan}, Source=${sourceRequestId || 'MANUAL'}`);
      setFeedback(isAr ? 'تم تفعيل الاشتراك بنجاح.' : 'Subscription activated.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Failed to grant subscription.');
    } finally {
      setBusy(false);
    }
  };

  const handleRevokeSubscription = async (targetUid: string) => {
    setBusy(true);
    try {
      await updateDoc(doc(db, 'subscriptions', targetUid), {
        status: 'REVOKED',
        endAt: Timestamp.fromMillis(Date.now()),
        updatedAt: serverTimestamp(),
      });
      await writeAudit('REVOKE_SUBSCRIPTION', targetUid, 'Revoked via web developer dashboard');
      setFeedback(isAr ? 'تم إيقاف الاشتراك.' : 'Subscription revoked.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Revoke failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleReviewRequest = async (reqItem: SubscriptionRequest, approve: boolean) => {
    setBusy(true);
    setErrorFeedback('');
    setFeedback('');
    try {
      await updateDoc(doc(db, 'subscription_requests', reqItem.id), {
        status: approve ? 'APPROVED' : 'REJECTED',
        reviewNote: reviewNote.trim().slice(0, 400) || (approve ? 'تمت الموافقة' : 'مرفوض'),
        reviewedBy: user.email || '',
        updatedAt: serverTimestamp(),
      });

      if (approve) {
        await handleGrantSubscription(
          reqItem.userId,
          reqItem.userName,
          reqItem.userEmail,
          reqItem.planDuration,
          reqItem.id
        );
      } else {
        const notifId = `un_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
        await setDoc(doc(db, 'user_notifications', notifId), {
          targetUserId: reqItem.userId,
          title: `تحديث طلب الدفع ${reqItem.requestCode}`,
          message: `تم رفض الطلب: ${reviewNote.trim() || 'يرجى التحقق من رقم العملية وإعادة المحاولة.'}`,
          type: 'WARNING',
          createdBy: user.email || '',
          createdAt: serverTimestamp(),
        });
        await writeAudit('REJECT_PAYMENT', reqItem.id, reviewNote.trim() || 'Rejected');
      }
      setReviewNote('');
      setFeedback(approve ? (isAr ? 'تم قبول الدفع وتفعيل الاشتراك.' : 'Approved.') : (isAr ? 'تم رفض الطلب.' : 'Rejected.'));
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Review action failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleSavePlatformConfig = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setFeedback('');
    setErrorFeedback('');
    try {
      await setDoc(doc(db, 'app_config', 'payment_settings'), {
        ...payDraft,
        weeklyPriceSyp: Math.max(1, Math.round(Number(payDraft.weeklyPriceSyp))),
        monthlyPriceSyp: Math.max(1, Math.round(Number(payDraft.monthlyPriceSyp))),
        yearlyPriceSyp: Math.max(1, Math.round(Number(payDraft.yearlyPriceSyp))),
        updatedAt: serverTimestamp(),
      });

      const startMs = trialConfig.trialStartAt ?? Date.now();
      const days = Math.max(1, Math.round(Number(trialDaysDraft)));
      await setDoc(doc(db, 'app_config', 'platform_settings'), {
        trialEnabled: Boolean(trialEnabledDraft),
        trialDurationDays: days,
        trialStartAt: Timestamp.fromMillis(startMs),
        trialEndAt: Timestamp.fromMillis(startMs + days * DAY_IN_MILLIS),
        updatedAt: serverTimestamp(),
      });

      await setDoc(doc(db, 'app_config', 'ai_models'), {
        ...aiDraft,
        dailyFreeLimit: Math.max(1, Math.round(Number(aiDraft.dailyFreeLimit))),
        dailyProLimit: Math.max(1, Math.round(Number(aiDraft.dailyProLimit))),
        dailyPlusLimit: Math.max(1, Math.round(Number(aiDraft.dailyPlusLimit))),
        updatedAt: serverTimestamp(),
      });

      await writeAudit('UPDATE_PLATFORM_CONFIG', 'app_config', 'Updated payment, trial, and AI configs');
      setFeedback(isAr ? 'تم حفظ إعدادات الأسعار والمدفوعات والتجربة والنماذج ومزامنتها مع التطبيق.' : 'Configs saved and synced.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Save config failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleUploadApk = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setFeedback('');
    setErrorFeedback('');
    try {
      let releaseObj: ApkRelease | null = null;
      if (apkFile) {
        const token = await user.getIdToken();
        const formData = new FormData();
        formData.append('versionName', apkVersion.trim());
        formData.append('versionCode', apkCode.trim());
        formData.append('releaseNotesAr', apkNotesAr.trim());
        formData.append('releaseNotesEn', apkNotesEn.trim());
        formData.append('apk', apkFile);

        const resp = await fetch('/api/apk/upload', {
          method: 'POST',
          headers: { Authorization: `Bearer ${token}` },
          body: formData,
        });
        const data = await resp.json();
        if (!resp.ok) {
          throw new Error(data.error || 'APK upload endpoint failed.');
        }
        releaseObj = data.release as ApkRelease;
      } else {
        if (!isSafeHttpOrLocalUrl(apkExternalUrl)) {
          throw new Error(isAr ? 'اختر ملف APK أو أدخل رابط تحميل HTTPS صالح.' : 'Choose an APK file or valid HTTPS URL.');
        }
        const id = `rel_v${apkVersion.replace(/[^A-Za-z0-9]/g, '_')}_${apkCode}`;
        releaseObj = {
          id,
          versionName: apkVersion.trim(),
          versionCode: Math.max(1, parseInt(apkCode, 10) || 2),
          packageName: 'com.aistudio.thawraplus.syqrmz',
          fileName: `thawra-plus-v${apkVersion.trim()}.apk`,
          fileSizeBytes: 34977081,
          fileSizeReadable: '33.4 MB',
          sha256: apkSha256.trim() || 'verified-external-release',
          downloadUrl: apkExternalUrl.trim(),
          releaseNotesAr: apkNotesAr.trim(),
          releaseNotesEn: apkNotesEn.trim(),
          minAndroidVersion: 'Android 8.0+',
          updatedAt: new Date().toISOString(),
          isLatest: true,
        };
      }

      if (releaseObj) {
        await setDoc(doc(db, 'apk_releases', releaseObj.id), {
          ...releaseObj,
          updatedAt: serverTimestamp(),
        });
        await setDoc(doc(db, 'app_config', 'apk_release'), {
          ...releaseObj,
          updatedAt: serverTimestamp(),
        });
        await writeAudit('PUBLISH_APK_RELEASE', releaseObj.id, `v${releaseObj.versionName}`);
        setApkFile(null);
        setFeedback(isAr ? `تم نشر الإصدار v${releaseObj.versionName} بنجاح!` : `Published v${releaseObj.versionName}`);
      }
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'APK publish failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleSaveSiteContent = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      await setDoc(doc(db, 'app_config', 'site_content'), {
        ...cmsDraft,
        updatedAt: serverTimestamp(),
      });
      await writeAudit('UPDATE_SITE_CONTENT', 'app_config/site_content', 'Updated website copy & FAQ');
      setFeedback(isAr ? 'تم تحديث محتوى الموقع الرسمي.' : 'Website content saved.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Failed to save site content.');
    } finally {
      setBusy(false);
    }
  };

  const handleSendUserNotification = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!notifTitle.trim() || !notifBody.trim()) return;
    setBusy(true);
    try {
      const id = `un_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
      await setDoc(doc(db, 'user_notifications', id), {
        targetUserId: notifTarget.trim() || 'ALL',
        title: notifTitle.trim().slice(0, 140),
        message: notifBody.trim().slice(0, 1000),
        type: 'UPDATE',
        createdBy: user.email || '',
        createdAt: serverTimestamp(),
      });
      setNotifTitle('');
      setNotifBody('');
      setFeedback(isAr ? 'تم إرسال الإشعار إلى المستخدمين (في التطبيق والموقع).' : 'Notification dispatched.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Notification dispatch failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleAdminReplyTicket = async (tkt: SupportTicket, markResolved = false) => {
    const msg = (ticketReplyMap[tkt.id] || '').trim();
    if (!msg && !markResolved) return;
    setBusy(true);
    try {
      if (msg) {
        const repId = `rep_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
        await setDoc(doc(db, 'support_tickets', tkt.id, 'replies', repId), {
          ticketId: tkt.id,
          ticketOwnerId: tkt.userId,
          senderId: user.uid,
          senderName: 'إدارة تورة AI',
          senderRole: 'SUPPORT',
          message: msg.slice(0, 2000),
          createdAt: serverTimestamp(),
        });
      }
      await updateDoc(doc(db, 'support_tickets', tkt.id), {
        status: markResolved ? 'RESOLVED' : 'IN_PROGRESS',
        repliesCount: (tkt.repliesCount || 0) + (msg ? 1 : 0),
        ...(msg ? { lastReplyPreview: msg.slice(0, 500) } : {}),
        updatedAt: serverTimestamp(),
      });
      setTicketReplyMap((prev) => ({ ...prev, [tkt.id]: '' }));
      setFeedback(isAr ? 'تم تحديث التذكرة والرد بنجاح.' : 'Ticket updated.');
    } catch (err) {
      setErrorFeedback(err instanceof Error ? err.message : 'Ticket reply failed.');
    } finally {
      setBusy(false);
    }
  };

  const filteredUsers = users.filter((u) => {
    const sub = subsMap[u.userId];
    const now = Date.now();
    const isSub = sub?.status === 'ACTIVE' && (sub.endAt || 0) > now;
    const isExp = sub?.status === 'EXPIRED' || (sub?.status === 'ACTIVE' && (sub.endAt || 0) <= now);
    if (userFilter === 'SUBSCRIBED') return isSub;
    if (userFilter === 'EXPIRED') return isExp;
    if (userFilter === 'FREE') return !isSub;
    return true;
  });

  return (
    <section className="section container">
      <div className="card" style={{ marginBottom: '1.25rem', borderColor: 'var(--sy-green)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div>
            <span className="badge badge-green">
              <ShieldCheck size={14} />
              {isAr ? 'لوحة تحكم المطور المحمية' : 'Verified Developer Console'}
            </span>
            <h2 style={{ margin: '0.4rem 0 0' }}>
              {isAr ? 'إدارة المنصة والتطبيق والموقع' : 'تورة AI Unified Control Center'}
            </h2>
          </div>
          <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
            <div className="badge badge-dark">{users.length} {isAr ? 'مستخدم' : 'Users'}</div>
            <div className="badge badge-red">
              {requests.filter((r) => r.status === 'PENDING').length} {isAr ? 'طلب دفع بانتظار المراجعة' : 'Pending Payments'}
            </div>
          </div>
        </div>
      </div>

      <div className="tabs">
        <button type="button" className={`tab-pill ${subTab === 'payments' ? 'active' : ''}`} onClick={() => setSubTab('payments')}>
          <CreditCard size={15} />
          {isAr ? `المدفوعات (${requests.filter((r) => r.status === 'PENDING').length})` : 'Payments'}
        </button>
        <button type="button" className={`tab-pill ${subTab === 'users' ? 'active' : ''}`} onClick={() => setSubTab('users')}>
          <Users size={15} />
          {isAr ? `المستخدمون (${users.length})` : 'Users'}
        </button>
        <button type="button" className={`tab-pill ${subTab === 'config' ? 'active' : ''}`} onClick={() => setSubTab('config')}>
          <Settings2 size={15} />
          {isAr ? 'الأسعار وبوابات الدفع والتجربة' : 'Pricing & Gateways'}
        </button>
        <button type="button" className={`tab-pill ${subTab === 'apk_cms' ? 'active' : ''}`} onClick={() => setSubTab('apk_cms')}>
          <PackagePlus size={15} />
          {isAr ? 'إصدارات APK ومحتوى الموقع' : 'APK & Website CMS'}
        </button>
        <button type="button" className={`tab-pill ${subTab === 'ops' ? 'active' : ''}`} onClick={() => setSubTab('ops')}>
          <Activity size={15} />
          {isAr ? 'الإشعارات والدعم والسجلات' : 'Alerts, Support & Logs'}
        </button>
      </div>

      {errorFeedback && <div className="alert alert-error">{errorFeedback}</div>}
      {feedback && <div className="alert alert-success">{feedback}</div>}

      {/* 1. Payment Requests Review */}
      {subTab === 'payments' && (
        <div className="card">
          <h3 style={{ marginTop: 0 }}>{isAr ? 'مراجعة طلبات الاشتراك والإيصالات' : 'Subscription Payment Queue'}</h3>
          <div className="field">
            <label>{isAr ? 'ملاحظة عند الموافقة أو الرفض (اختياري)' : 'Review Note (Optional)'}</label>
            <input
              className="input"
              value={reviewNote}
              onChange={(e) => setReviewNote(e.target.value)}
              placeholder={isAr ? 'اكتب سبب الرفض أو رسالة للمستخدم...' : 'Optional approval/rejection note...'}
            />
          </div>

          <div style={{ display: 'grid', gap: '0.85rem' }}>
            {requests.map((r) => {
              const safeProof = isSafeProofImageSrc(r.proofImageBase64);
              return (
                <div key={r.id} style={{ border: '1px solid var(--border-color)', borderRadius: 14, padding: '1rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
                    <div>
                      <strong className="mono">{r.requestCode}</strong> · <strong>{r.userName}</strong> ({r.userEmail})
                      <div style={{ fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
                        {r.planDuration} · <strong>{r.amountSyp} ل.س</strong> · {r.paymentMethod} · Ref: <span className="mono">{r.transactionRef}</span>
                      </div>
                    </div>
                    <span className={`badge ${r.status === 'APPROVED' ? 'badge-green' : r.status === 'REJECTED' ? 'badge-red' : 'badge-dark'}`}>
                      {r.status}
                    </span>
                  </div>

                  <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', marginTop: '0.75rem' }}>
                    {safeProof && (
                      <button type="button" className="btn btn-outline" onClick={() => setProofModalSrc(safeProof)}>
                        {isAr ? 'معاينة صورة الإيصال' : 'Inspect Receipt'}
                      </button>
                    )}
                    {r.status === 'PENDING' && (
                      <>
                        <button type="button" className="btn btn-primary" disabled={busy} onClick={() => handleReviewRequest(r, true)}>
                          <Check size={16} />
                          {isAr ? 'قبول وتفعيل' : 'Approve'}
                        </button>
                        <button type="button" className="btn btn-crimson" disabled={busy} onClick={() => handleReviewRequest(r, false)}>
                          <X size={16} />
                          {isAr ? 'رفض' : 'Reject'}
                        </button>
                      </>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* 2. Users Directory */}
      {subTab === 'users' && (
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
            <h3 style={{ margin: 0 }}>{isAr ? 'إدارة الحسابات والاشتراكات' : 'Users & Subscriptions'}</h3>
            <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
              {(['ALL', 'SUBSCRIBED', 'FREE', 'EXPIRED'] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  className={`tab-pill ${userFilter === f ? 'active' : ''}`}
                  onClick={() => setUserFilter(f)}
                >
                  {f}
                </button>
              ))}
            </div>
          </div>

          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>{isAr ? 'المستخدم' : 'User'}</th>
                  <th>{isAr ? 'البريد / الهاتف' : 'Contact'}</th>
                  <th>{isAr ? 'الوضع' : 'Status'}</th>
                  <th>{isAr ? 'إجراء سريع' : 'Quick Action'}</th>
                </tr>
              </thead>
              <tbody>
                {filteredUsers.map((u) => {
                  const sub = subsMap[u.userId];
                  const active = sub?.status === 'ACTIVE' && (sub.endAt || 0) > Date.now();
                  return (
                    <tr key={u.userId}>
                      <td>
                        <strong>{u.displayName}</strong>
                        <div className="mono" style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                          {u.membershipCode} · {u.governorate}
                        </div>
                      </td>
                      <td style={{ fontSize: '0.85rem' }}>
                        {u.email}<br />{u.phoneNumber}
                      </td>
                      <td>
                        <span className={`badge ${active ? 'badge-green' : 'badge-dark'}`}>
                          {active ? `${sub.planType} (${formatShortDate(sub.endAt, lang)})` : sub?.status || 'FREE'}
                        </span>
                      </td>
                      <td>
                        <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
                          <button type="button" className="btn btn-outline" style={{ padding: '0.3rem 0.6rem', minHeight: 34 }} disabled={busy} onClick={() => handleGrantSubscription(u.userId, u.displayName, u.email, 'WEEKLY')}>
                            +7d
                          </button>
                          <button type="button" className="btn btn-primary" style={{ padding: '0.3rem 0.6rem', minHeight: 34 }} disabled={busy} onClick={() => handleGrantSubscription(u.userId, u.displayName, u.email, 'MONTHLY')}>
                            +30d
                          </button>
                          <button type="button" className="btn btn-outline" style={{ padding: '0.3rem 0.6rem', minHeight: 34 }} disabled={busy} onClick={() => handleGrantSubscription(u.userId, u.displayName, u.email, 'YEARLY')}>
                            +1y
                          </button>
                          {active && (
                            <button type="button" className="btn btn-crimson" style={{ padding: '0.3rem 0.6rem', minHeight: 34 }} disabled={busy} onClick={() => handleRevokeSubscription(u.userId)}>
                              {isAr ? 'إيقاف' : 'Revoke'}
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* 3. Pricing, Gateways, Trial, AI Models */}
      {subTab === 'config' && (
        <form className="card" onSubmit={handleSavePlatformConfig}>
          <h3 style={{ marginTop: 0 }}>{isAr ? 'إعدادات الأسعار، المحافظ، التجربة، والنماذج' : 'Pricing, Gateways, Trial & AI Config'}</h3>
          <div className="grid-3">
            <div className="field">
              <label>{isAr ? 'سعر الأسبوعي (ل.س)' : 'Weekly SYP'}</label>
              <input className="input" type="number" min={1} value={payDraft.weeklyPriceSyp} onChange={(e) => setPayDraft({ ...payDraft, weeklyPriceSyp: Number(e.target.value) })} />
            </div>
            <div className="field">
              <label>{isAr ? 'سعر الشهري (ل.س)' : 'Monthly SYP'}</label>
              <input className="input" type="number" min={1} value={payDraft.monthlyPriceSyp} onChange={(e) => setPayDraft({ ...payDraft, monthlyPriceSyp: Number(e.target.value) })} />
            </div>
            <div className="field">
              <label>{isAr ? 'سعر السنوي (ل.س)' : 'Yearly SYP'}</label>
              <input className="input" type="number" min={1} value={payDraft.yearlyPriceSyp} onChange={(e) => setPayDraft({ ...payDraft, yearlyPriceSyp: Number(e.target.value) })} />
            </div>
          </div>

          <div className="grid-3">
            <div className="field">
              <label>
                <input type="checkbox" checked={payDraft.shamCashEnabled} onChange={(e) => setPayDraft({ ...payDraft, shamCashEnabled: e.target.checked })} />{' '}
                {isAr ? 'تفعيل شام كاش — الرقم/المعرف:' : 'Sham Cash Number:'}
              </label>
              <input className="input" value={payDraft.shamCashNumber} onChange={(e) => setPayDraft({ ...payDraft, shamCashNumber: e.target.value })} />
            </div>
            <div className="field">
              <label>
                <input type="checkbox" checked={payDraft.syriatelCashEnabled} onChange={(e) => setPayDraft({ ...payDraft, syriatelCashEnabled: e.target.checked })} />{' '}
                {isAr ? 'تفعيل سيريتل كاش — الرقم:' : 'Syriatel Cash Number:'}
              </label>
              <input className="input" value={payDraft.syriatelCashNumber} onChange={(e) => setPayDraft({ ...payDraft, syriatelCashNumber: e.target.value })} />
            </div>
            <div className="field">
              <label>
                <input type="checkbox" checked={payDraft.mtnCashEnabled} onChange={(e) => setPayDraft({ ...payDraft, mtnCashEnabled: e.target.checked })} />{' '}
                {isAr ? 'تفعيل MTN كاش — الرقم:' : 'MTN Cash Number:'}
              </label>
              <input className="input" value={payDraft.mtnCashNumber} onChange={(e) => setPayDraft({ ...payDraft, mtnCashNumber: e.target.value })} />
            </div>
          </div>

          <div className="grid-2" style={{ marginTop: '0.5rem' }}>
            <div className="field">
              <label>
                <input type="checkbox" checked={trialEnabledDraft} onChange={(e) => setTrialEnabledDraft(e.target.checked)} />{' '}
                {isAr ? 'تفعيل التجربة الشاملة للجميع (الأيام):' : 'Enable Global Launch Trial (Days):'}
              </label>
              <input className="input" type="number" min={1} max={365} value={trialDaysDraft} onChange={(e) => setTrialDaysDraft(Number(e.target.value))} />
            </div>
            <div className="field">
              <label>{isAr ? 'معرّفات نماذج الذكاء (FREE / PRO / PLUS)' : 'Model IDs (Free / Pro / Plus)'}</label>
              <div style={{ display: 'flex', gap: '0.4rem' }}>
                <input className="input mono" value={aiDraft.freeModelId} onChange={(e) => setAiDraft({ ...aiDraft, freeModelId: e.target.value })} />
                <input className="input mono" value={aiDraft.proModelId} onChange={(e) => setAiDraft({ ...aiDraft, proModelId: e.target.value })} />
                <input className="input mono" value={aiDraft.plusModelId} onChange={(e) => setAiDraft({ ...aiDraft, plusModelId: e.target.value })} />
              </div>
            </div>
          </div>

          <button type="submit" className="btn btn-primary" disabled={busy}>
            {isAr ? 'حفظ ومزامنة جميع الإعدادات' : 'Save & Sync All Settings'}
          </button>
        </form>
      )}

      {/* 4. APK Releases & Website CMS */}
      {subTab === 'apk_cms' && (
        <div className="grid-2">
          <form className="card" onSubmit={handleUploadApk}>
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Upload size={19} color="var(--sy-green)" />
              {isAr ? 'رفع أو تحديث ملف APK الرسمي' : 'Publish / Upload New APK Release'}
            </h3>
            <div className="grid-2">
              <div className="field">
                <label>{isAr ? 'رقم الإصدار (مثال 1.1)' : 'Version Name'}</label>
                <input className="input" required value={apkVersion} onChange={(e) => setApkVersion(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'رمز البناء Build Code' : 'Version Code'}</label>
                <input className="input" type="number" min={1} required value={apkCode} onChange={(e) => setApkCode(e.target.value)} />
              </div>
            </div>

            <div className="field">
              <label>{isAr ? 'اختر ملف .apk للرفع إلى الخادم (يتم فحص التوقيع وحساب SHA-256 تلقائيًا)' : 'Select .apk binary file'}</label>
              <input className="input" type="file" accept=".apk,application/vnd.android.package-archive" onChange={(e) => setApkFile(e.target.files?.[0] || null)} />
            </div>

            <div className="field">
              <label>{isAr ? 'أو أدخل رابط APK خارجي HTTPS (اختياري عند عدم رفع ملف)' : 'Or external HTTPS APK URL'}</label>
              <input className="input" value={apkExternalUrl} onChange={(e) => setApkExternalUrl(e.target.value)} placeholder="https://..." />
            </div>
            {apkExternalUrl && (
              <div className="field">
                <label>SHA-256</label>
                <input className="input mono" value={apkSha256} onChange={(e) => setApkSha256(e.target.value)} />
              </div>
            )}

            <div className="field">
              <label>{isAr ? 'ملاحظات الإصدار بالعربية' : 'Release Notes (AR)'}</label>
              <textarea className="textarea" rows={2} value={apkNotesAr} onChange={(e) => setApkNotesAr(e.target.value)} />
            </div>
            <div className="field">
              <label>{isAr ? 'ملاحظات الإصدار بالإنجليزية' : 'Release Notes (EN)'}</label>
              <textarea className="textarea" rows={2} value={apkNotesEn} onChange={(e) => setApkNotesEn(e.target.value)} />
            </div>

            <button type="submit" className="btn btn-primary" disabled={busy}>
              <PackagePlus size={17} />
              {isAr ? 'نشر التحديث وتحديث رابط التحميل' : 'Publish APK Release'}
            </button>
            <div style={{ marginTop: '0.8rem', fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
              {isAr ? `عدد الإصدارات المسجلة: ${releases.length}` : `Tracked releases: ${releases.length}`}
            </div>
          </form>

          <form className="card" onSubmit={handleSaveSiteContent}>
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Globe size={19} color="var(--sy-green)" />
              {isAr ? 'تعديل نصوص الموقع الرئيسي' : 'Edit Website Content'}
            </h3>
            <div className="field">
              <label>{isAr ? 'العنوان الرئيسي (عربي)' : 'Hero Title (AR)'}</label>
              <input className="input" value={cmsDraft.heroTitleAr} onChange={(e) => setCmsDraft({ ...cmsDraft, heroTitleAr: e.target.value })} />
            </div>
            <div className="field">
              <label>{isAr ? 'العنوان الرئيسي (إنجليزي)' : 'Hero Title (EN)'}</label>
              <input className="input" value={cmsDraft.heroTitleEn} onChange={(e) => setCmsDraft({ ...cmsDraft, heroTitleEn: e.target.value })} />
            </div>
            <div className="field">
              <label>{isAr ? 'الوصف التعريفي (عربي)' : 'Hero Subtitle (AR)'}</label>
              <textarea className="textarea" rows={3} value={cmsDraft.heroSubtitleAr} onChange={(e) => setCmsDraft({ ...cmsDraft, heroSubtitleAr: e.target.value })} />
            </div>
            <div className="field">
              <label>{isAr ? 'بريد الدعم الظاهر للزوار' : 'Public Support Email'}</label>
              <input className="input" value={cmsDraft.supportEmail} onChange={(e) => setCmsDraft({ ...cmsDraft, supportEmail: e.target.value })} />
            </div>
            <button type="submit" className="btn btn-primary" disabled={busy}>
              {isAr ? 'حفظ محتوى الموقع' : 'Save Website Copy'}
            </button>
          </form>
        </div>
      )}

      {/* 5. Send Notifications, Alerts, Support & Logs */}
      {subTab === 'ops' && (
        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <BellRing size={19} color="var(--sy-green)" />
              {isAr ? 'إرسال إشعار للمستخدمين (التطبيق + الموقع)' : 'Send User Notification'}
            </h3>
            <form onSubmit={handleSendUserNotification}>
              <div className="field">
                <label>{isAr ? 'المستهدف (ALL للجميع أو UID محدد)' : 'Target (ALL or specific UID)'}</label>
                <input className="input mono" value={notifTarget} onChange={(e) => setNotifTarget(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'عنوان الإشعار' : 'Notification Title'}</label>
                <input className="input" required value={notifTitle} onChange={(e) => setNotifTitle(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'نص الرسالة' : 'Message'}</label>
                <textarea className="textarea" rows={3} required value={notifBody} onChange={(e) => setNotifBody(e.target.value)} />
              </div>
              <button type="submit" className="btn btn-primary" disabled={busy}>
                <Send size={16} />
                {isAr ? 'إرسال الإشعار الآن' : 'Broadcast Notification'}
              </button>
            </form>

            <h4 style={{ marginTop: '1.5rem' }}>{isAr ? 'تنبيهات النظام للمطور' : 'Developer Alert Feed'}</h4>
            <div style={{ display: 'grid', gap: '0.5rem', maxHeight: 260, overflowY: 'auto' }}>
              {devNotifs.map((n) => (
                <div key={n.id} style={{ border: '1px solid var(--border-color)', borderRadius: 10, padding: '0.6rem', fontSize: '0.85rem' }}>
                  <strong>[{n.type}]</strong> {n.message}
                  <div style={{ fontSize: '0.75rem', color: 'var(--text-secondary)' }}>{formatShortDate(n.createdAt, lang)}</div>
                </div>
              ))}
            </div>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <MessageSquare size={19} color="var(--sy-green)" />
              {isAr ? `تذاكر الدعم الفني (${tickets.length})` : `Support Tickets (${tickets.length})`}
            </h3>
            <div style={{ display: 'grid', gap: '0.65rem', maxHeight: 300, overflowY: 'auto', marginBottom: '1.25rem' }}>
              {tickets.map((tkt) => (
                <div key={tkt.id} style={{ border: '1px solid var(--border-color)', borderRadius: 12, padding: '0.75rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                    <strong>{tkt.ticketNumber} · {tkt.title}</strong>
                    <span className="badge badge-dark">{tkt.status}</span>
                  </div>
                  <div style={{ fontSize: '0.82rem', color: 'var(--text-secondary)' }}>{tkt.userName} ({tkt.userEmail})</div>
                  <p style={{ margin: '0.35rem 0', fontSize: '0.88rem' }}>{tkt.description}</p>
                  <div style={{ display: 'flex', gap: '0.4rem' }}>
                    <input
                      className="input"
                      value={ticketReplyMap[tkt.id] || ''}
                      onChange={(e) => setTicketReplyMap({ ...ticketReplyMap, [tkt.id]: e.target.value })}
                      placeholder={isAr ? 'رد الدعم الفني...' : 'Support reply...'}
                    />
                    <button type="button" className="btn btn-primary" disabled={busy} onClick={() => handleAdminReplyTicket(tkt, false)}>
                      <Send size={14} />
                    </button>
                    <button type="button" className="btn btn-outline" disabled={busy} onClick={() => handleAdminReplyTicket(tkt, true)}>
                      <Check size={14} />
                    </button>
                  </div>
                </div>
              ))}
            </div>

            <h4>{isAr ? `سجلات المراقبة والأخطاء (${auditLogs.length + errorLogs.length})` : 'Audit & Error Logs'}</h4>
            <div style={{ display: 'grid', gap: '0.4rem', maxHeight: 200, overflowY: 'auto', fontSize: '0.82rem' }}>
              {errorLogs.map((e) => (
                <div key={e.id} style={{ padding: '0.45rem', background: 'var(--sy-red-soft)', borderRadius: 8 }}>
                  <strong>[ERR {e.source}]</strong> {e.message}
                </div>
              ))}
              {auditLogs.map((a) => (
                <div key={a.id} style={{ padding: '0.45rem', background: 'var(--bg-elevated)', borderRadius: 8 }}>
                  <strong>[{a.action}]</strong> {a.targetId} — {a.details}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {proofModalSrc && (
        <div className="modal-backdrop" onClick={() => setProofModalSrc(null)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.8rem' }}>
              <h3 style={{ margin: 0 }}>{isAr ? 'صورة إيصال التحويل' : 'Payment Receipt Proof'}</h3>
              <button type="button" className="btn-icon" onClick={() => setProofModalSrc(null)}>
                <X size={18} />
              </button>
            </div>
            <img src={proofModalSrc} alt="Receipt proof" style={{ width: '100%', borderRadius: 12 }} />
          </div>
        </div>
      )}
    </section>
  );
};
