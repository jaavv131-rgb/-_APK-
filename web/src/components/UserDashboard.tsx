import React, { useEffect, useState } from 'react';
import {
  EmailAuthProvider,
  reauthenticateWithCredential,
  signOut,
  updatePassword,
  updateProfile,
  User,
} from 'firebase/auth';
import {
  collection,
  doc,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore';
import {
  Bell,
  Cpu,
  History,
  KeyRound,
  LogOut,
  MessageSquarePlus,
  Send,
  ShieldCheck,
  UserCog,
} from 'lucide-react';
import {
  AccessResolution,
  AiModelsPlatformConfig,
  AppView,
  Lang,
  SubscriptionHistoryEntry,
  SubscriptionRequest,
  SupportReply,
  SupportTicket,
  UserAccount,
  UserNotification,
} from '../types';
import { auth, db, formatShortDate, isSafeHttpOrLocalUrl, toMillis } from '../lib/firebase';
import { SYRIAN_GOVERNORATES } from '../lib/i18n';

interface UserDashboardProps {
  lang: Lang;
  user: User;
  account: UserAccount | null;
  access: AccessResolution;
  aiConfig: AiModelsPlatformConfig;
  onNavigate: (view: AppView) => void;
}

export const UserDashboard: React.FC<UserDashboardProps> = ({
  lang,
  user,
  account,
  access,
  aiConfig,
  onNavigate,
}) => {
  const isAr = lang === 'ar';
  const [tab, setTab] = useState<'overview' | 'payments' | 'support' | 'settings'>('overview');

  const [requests, setRequests] = useState<SubscriptionRequest[]>([]);
  const [history, setHistory] = useState<SubscriptionHistoryEntry[]>([]);
  const [notifications, setNotifications] = useState<UserNotification[]>([]);
  const [tickets, setTickets] = useState<SupportTicket[]>([]);
  const [activeTicketId, setActiveTicketId] = useState<string | null>(null);
  const [replies, setReplies] = useState<SupportReply[]>([]);

  // Support creation
  const [ticketTitle, setTicketTitle] = useState('');
  const [ticketDesc, setTicketDesc] = useState('');
  const [replyText, setReplyText] = useState('');

  // Settings form
  const [editName, setEditName] = useState(account?.displayName || user.displayName || '');
  const [editPhone, setEditPhone] = useState(account?.phoneNumber || '');
  const [editGov, setEditGov] = useState(account?.governorate || 'درعا');
  const [editBio, setEditBio] = useState(account?.bio || '');
  const [editPhoto, setEditPhoto] = useState(account?.photoUrl || '');

  // Password form
  const [currentPass, setCurrentPass] = useState('');
  const [newPass, setNewPass] = useState('');
  const [confirmPass, setConfirmPass] = useState('');

  const [statusMsg, setStatusMsg] = useState('');
  const [errorMsg, setErrorMsg] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    setEditName(account?.displayName || user.displayName || '');
    setEditPhone(account?.phoneNumber || '');
    setEditGov(account?.governorate || 'درعا');
    setEditBio(account?.bio || '');
    setEditPhoto(account?.photoUrl || '');
  }, [account, user.displayName]);

  useEffect(() => {
    const reqQ = query(
      collection(db, 'subscription_requests'),
      where('userId', '==', user.uid),
      orderBy('createdAt', 'desc')
    );
    const unsubReq = onSnapshot(reqQ, (snap) => {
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
            status: (x.status || 'PENDING') as SubscriptionRequest['status'],
            reviewNote: String(x.reviewNote || ''),
            createdAt: toMillis(x.createdAt) ?? undefined,
          };
        })
      );
    });

    const histQ = query(
      collection(db, 'subscription_history'),
      where('userId', '==', user.uid),
      orderBy('createdAt', 'desc')
    );
    const unsubHist = onSnapshot(histQ, (snap) => {
      setHistory(
        snap.docs.map((d) => {
          const x = d.data();
          return {
            id: d.id,
            userId: String(x.userId || ''),
            planDuration: String(x.planDuration || ''),
            amountSyp: Number(x.amountSyp || 0),
            paymentMethod: String(x.paymentMethod || ''),
            status: String(x.status || ''),
            note: String(x.note || ''),
            createdAt: toMillis(x.createdAt) ?? undefined,
          };
        })
      );
    });

    const notifQ = query(
      collection(db, 'user_notifications'),
      where('targetUserId', 'in', [user.uid, 'ALL']),
      orderBy('createdAt', 'desc')
    );
    const unsubNotif = onSnapshot(
      notifQ,
      (snap) => {
        setNotifications(
          snap.docs.map((d) => {
            const x = d.data();
            return {
              id: d.id,
              targetUserId: String(x.targetUserId || ''),
              title: String(x.title || ''),
              message: String(x.message || ''),
              type: (x.type || 'INFO') as UserNotification['type'],
              createdAt: toMillis(x.createdAt) ?? undefined,
            };
          })
        );
      },
      () => {
        // Fallback if composite index still warming
      }
    );

    const ticketQ = query(
      collection(db, 'support_tickets'),
      where('userId', '==', user.uid),
      orderBy('updatedAt', 'desc')
    );
    const unsubTickets = onSnapshot(ticketQ, (snap) => {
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
            lastReplyPreview: String(x.lastReplyPreview || ''),
            createdAt: toMillis(x.createdAt) ?? undefined,
            updatedAt: toMillis(x.updatedAt) ?? undefined,
          };
        })
      );
    });

    return () => {
      unsubReq();
      unsubHist();
      unsubNotif();
      unsubTickets();
    };
  }, [user.uid]);

  useEffect(() => {
    if (!activeTicketId) {
      setReplies([]);
      return;
    }
    const q = query(
      collection(db, 'support_tickets', activeTicketId, 'replies'),
      orderBy('createdAt', 'asc')
    );
    return onSnapshot(q, (snap) => {
      setReplies(
        snap.docs.map((d) => {
          const x = d.data();
          return {
            id: d.id,
            ticketId: String(x.ticketId || activeTicketId),
            ticketOwnerId: String(x.ticketOwnerId || ''),
            senderId: String(x.senderId || ''),
            senderName: String(x.senderName || ''),
            senderRole: (x.senderRole || 'USER') as 'USER' | 'SUPPORT',
            message: String(x.message || ''),
            createdAt: toMillis(x.createdAt) ?? undefined,
          };
        })
      );
    });
  }, [activeTicketId]);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setStatusMsg('');
    const safeName = editName.trim().slice(0, 80);
    if (!safeName) {
      setErrorMsg(isAr ? 'الاسم مطلوب.' : 'Display name required.');
      return;
    }
    const trimmedPhoto = editPhoto.trim().slice(0, 500);
    if (trimmedPhoto && !isSafeHttpOrLocalUrl(trimmedPhoto)) {
      setErrorMsg(isAr ? 'رابط الصورة يجب أن يكون https:// صالح.' : 'Photo URL must be valid http(s).');
      return;
    }

    setBusy(true);
    try {
      await updateProfile(user, {
        displayName: safeName,
        ...(trimmedPhoto ? { photoURL: trimmedPhoto } : {}),
      });
      await updateDoc(doc(db, 'users', user.uid), {
        displayName: safeName,
        phoneNumber: editPhone.trim().slice(0, 30),
        governorate: editGov.trim().slice(0, 60),
        bio: editBio.trim().slice(0, 240),
        photoUrl: trimmedPhoto,
        updatedAt: serverTimestamp(),
      });
      await updateDoc(doc(db, 'public_profiles', user.uid), {
        displayName: safeName,
        governorate: editGov.trim().slice(0, 60),
        bio: editBio.trim().slice(0, 240),
        photoUrl: trimmedPhoto,
        updatedAt: serverTimestamp(),
      });
      setStatusMsg(isAr ? 'تم تحديث بيانات الحساب ومزامنتها مع التطبيق.' : 'Profile updated and synced.');
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Update failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setStatusMsg('');
    if (!user.email) {
      setErrorMsg(isAr ? 'الحساب مسجل بدون كلمة مرور بريد.' : 'Account does not have email/password.');
      return;
    }
    if (newPass.length < 6 || newPass !== confirmPass) {
      setErrorMsg(isAr ? 'تأكد من طول كلمة المرور الجديدة وتطابقها.' : 'Check new password length and confirmation.');
      return;
    }
    setBusy(true);
    try {
      const cred = EmailAuthProvider.credential(user.email, currentPass);
      await reauthenticateWithCredential(user, cred);
      await updatePassword(user, newPass);
      setCurrentPass('');
      setNewPass('');
      setConfirmPass('');
      setStatusMsg(isAr ? 'تم تغيير كلمة المرور بنجاح.' : 'Password updated successfully.');
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Password update failed.');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setStatusMsg('');
    if (!ticketTitle.trim() || !ticketDesc.trim()) return;
    setBusy(true);
    try {
      const id = `tkt_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
      const ticketNumber = `THW-${Math.floor(10000 + Math.random() * 90000)}`;
      const userName = (account?.displayName || user.displayName || 'مستخدم تورة AI').slice(0, 80);
      await setDoc(doc(db, 'support_tickets', id), {
        ticketNumber,
        userId: user.uid,
        userName,
        userEmail: (user.email || '').slice(0, 120),
        title: ticketTitle.trim().slice(0, 140),
        description: ticketDesc.trim().slice(0, 3000),
        status: 'OPEN',
        repliesCount: 0,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      setTicketTitle('');
      setTicketDesc('');
      setActiveTicketId(id);
      setStatusMsg(isAr ? `تم فتح التذكرة ${ticketNumber}` : `Ticket ${ticketNumber} opened.`);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Failed to create ticket.');
    } finally {
      setBusy(false);
    }
  };

  const handleSendReply = async (ticket: SupportTicket) => {
    if (!replyText.trim()) return;
    setBusy(true);
    try {
      const replyId = `rep_${crypto.randomUUID().replace(/-/g, '').slice(0, 14)}`;
      const senderName = (account?.displayName || user.displayName || 'مستخدم').slice(0, 80);
      await setDoc(doc(db, 'support_tickets', ticket.id, 'replies', replyId), {
        ticketId: ticket.id,
        ticketOwnerId: ticket.userId,
        senderId: user.uid,
        senderName,
        senderRole: 'USER',
        message: replyText.trim().slice(0, 2000),
        createdAt: serverTimestamp(),
      });
      await updateDoc(doc(db, 'support_tickets', ticket.id), {
        repliesCount: (ticket.repliesCount || 0) + 1,
        lastReplyPreview: replyText.trim().slice(0, 500),
        updatedAt: serverTimestamp(),
      });
      setReplyText('');
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Reply failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="section container">
      {/* Header Profile Card */}
      <div className="card" style={{ marginBottom: '1.5rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
            <img
              src={
                account?.photoUrl && isSafeHttpOrLocalUrl(account.photoUrl)
                  ? account.photoUrl
                  : '/assets/ic_thawra_logo.jpg'
              }
              alt={account?.displayName || 'User'}
              style={{ width: 64, height: 64, borderRadius: '50%', objectFit: 'cover', border: '2px solid var(--sy-green)' }}
            />
            <div>
              <h2 style={{ margin: 0, fontWeight: 900 }}>
                {account?.displayName || user.displayName || 'مستخدم تورة AI'}
              </h2>
              <div style={{ color: 'var(--text-secondary)', fontSize: '0.9rem' }}>
                {account?.email || user.email} · {account?.governorate || 'سوريا'}
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', marginTop: '0.4rem' }}>
                <span className="badge badge-dark mono">
                  {account?.membershipCode || 'THW-USER'}
                </span>
                <span className={`badge ${access.hasPaidModelsAccess ? 'badge-green' : 'badge-red'}`}>
                  <ShieldCheck size={13} />
                  {access.hasActivePaidSubscription
                    ? `${isAr ? 'اشتراك فعّال' : 'Active'} (${access.activePlan})`
                    : access.isInGlobalTrial
                      ? isAr ? `تجربة مجانية (${access.trialDaysRemaining} يوم)` : `Trial (${access.trialDaysRemaining}d)`
                      : isAr ? 'الباقة المجانية' : 'Free Tier'}
                </span>
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-primary" onClick={() => onNavigate('subscriptions')}>
              {isAr ? 'إدارة أو ترقية الاشتراك' : 'Upgrade Plan'}
            </button>
            <button type="button" className="btn btn-outline" onClick={() => signOut(auth)}>
              <LogOut size={17} />
              {isAr ? 'تسجيل الخروج' : 'Sign Out'}
            </button>
          </div>
        </div>
      </div>

      {/* Sub-Tabs */}
      <div className="tabs">
        <button type="button" className={`tab-pill ${tab === 'overview' ? 'active' : ''}`} onClick={() => setTab('overview')}>
          <Bell size={15} />
          {isAr ? `الحالة والإشعارات (${notifications.length})` : `Overview (${notifications.length})`}
        </button>
        <button type="button" className={`tab-pill ${tab === 'payments' ? 'active' : ''}`} onClick={() => setTab('payments')}>
          <History size={15} />
          {isAr ? `الطلبات والسجل (${requests.length})` : `Payments (${requests.length})`}
        </button>
        <button type="button" className={`tab-pill ${tab === 'support' ? 'active' : ''}`} onClick={() => setTab('support')}>
          <MessageSquarePlus size={15} />
          {isAr ? `الدعم الفني (${tickets.length})` : `Support (${tickets.length})`}
        </button>
        <button type="button" className={`tab-pill ${tab === 'settings' ? 'active' : ''}`} onClick={() => setTab('settings')}>
          <UserCog size={15} />
          {isAr ? 'تعديل الحساب وكلمة المرور' : 'Account Settings'}
        </button>
      </div>

      {errorMsg && <div className="alert alert-error">{errorMsg}</div>}
      {statusMsg && <div className="alert alert-success">{statusMsg}</div>}

      {tab === 'overview' && (
        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Cpu size={19} color="var(--sy-green)" />
              {isAr ? 'النماذج المتاحة لحسابك الآن' : 'Unlocked AI Models'}
            </h3>
            <div style={{ display: 'grid', gap: '0.7rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', padding: '0.7rem', borderRadius: 12, background: 'var(--bg-elevated)' }}>
                <strong>THAWRA ({aiConfig.freeModelId})</strong>
                <span className="badge badge-green">{isAr ? 'مفتوح دائمًا' : 'Unlocked'}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', padding: '0.7rem', borderRadius: 12, background: 'var(--bg-elevated)' }}>
                <strong>THAWRA PRO ({aiConfig.proModelId})</strong>
                <span className={`badge ${access.hasPaidModelsAccess ? 'badge-green' : 'badge-red'}`}>
                  {access.hasPaidModelsAccess ? (isAr ? 'متاح' : 'Unlocked') : isAr ? 'يتطلب اشتراكًا' : 'Locked'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', padding: '0.7rem', borderRadius: 12, background: 'var(--bg-elevated)' }}>
                <strong>THAWRA PLUS ({aiConfig.plusModelId})</strong>
                <span className={`badge ${access.hasPaidModelsAccess ? 'badge-green' : 'badge-red'}`}>
                  {access.hasPaidModelsAccess ? (isAr ? 'متاح' : 'Unlocked') : isAr ? 'يتطلب اشتراكًا' : 'Locked'}
                </span>
              </div>
            </div>
            <div style={{ marginTop: '1rem', fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
              {isAr ? 'تاريخ الانتهاء الموثق عبر الخادم:' : 'Verified Expiry:'}{' '}
              <strong>{formatShortDate(access.expiresAtMillis, lang)}</strong>
            </div>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <Bell size={19} color="var(--sy-green)" />
              {isAr ? 'الإشعارات الواردة من الإدارة' : 'Notifications from Developer'}
            </h3>
            {notifications.length === 0 ? (
              <p style={{ color: 'var(--text-secondary)' }}>
                {isAr ? 'لا توجد إشعارات جديدة حاليًا.' : 'No notifications yet.'}
              </p>
            ) : (
              <div style={{ display: 'grid', gap: '0.65rem' }}>
                {notifications.map((n) => (
                  <div
                    key={n.id}
                    style={{
                      border: '1px solid var(--border-color)',
                      borderRadius: 12,
                      padding: '0.75rem',
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                      <strong>{n.title}</strong>
                      <span style={{ fontSize: '0.78rem', color: 'var(--text-secondary)' }}>
                        {formatShortDate(n.createdAt, lang)}
                      </span>
                    </div>
                    <p style={{ margin: '0.35rem 0 0', fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
                      {n.message}
                    </p>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'payments' && (
        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0 }}>{isAr ? 'طلبات الدفع المقدمة' : 'My Payment Requests'}</h3>
            {requests.length === 0 ? (
              <p style={{ color: 'var(--text-secondary)' }}>{isAr ? 'لم ترسل أي طلبات بعد.' : 'No payment requests yet.'}</p>
            ) : (
              <div style={{ display: 'grid', gap: '0.75rem' }}>
                {requests.map((r) => (
                  <div key={r.id} style={{ border: '1px solid var(--border-color)', borderRadius: 12, padding: '0.85rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                      <strong className="mono">{r.requestCode}</strong>
                      <span
                        className={`badge ${
                          r.status === 'APPROVED'
                            ? 'badge-green'
                            : r.status === 'REJECTED'
                              ? 'badge-red'
                              : 'badge-dark'
                        }`}
                      >
                        {r.status}
                      </span>
                    </div>
                    <div style={{ fontSize: '0.88rem', color: 'var(--text-secondary)', marginTop: '0.35rem' }}>
                      {r.planDuration} · {r.amountSyp} {isAr ? 'ل.س' : 'SYP'} · {r.paymentMethod} · Ref: {r.transactionRef}
                    </div>
                    {r.reviewNote && (
                      <div style={{ fontSize: '0.84rem', marginTop: '0.35rem', color: 'var(--sy-green)' }}>
                        {isAr ? 'ملاحظة المطور:' : 'Note:'} {r.reviewNote}
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0 }}>{isAr ? 'سجل الاشتراكات' : 'Subscription History'}</h3>
            {history.length === 0 ? (
              <p style={{ color: 'var(--text-secondary)' }}>{isAr ? 'السجل فارغ حاليًا.' : 'No history entries yet.'}</p>
            ) : (
              <div style={{ display: 'grid', gap: '0.75rem' }}>
                {history.map((h) => (
                  <div key={h.id} style={{ border: '1px solid var(--border-color)', borderRadius: 12, padding: '0.85rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                      <strong>{h.planDuration} ({h.amountSyp} ل.س)</strong>
                      <span className="badge badge-dark">{h.status}</span>
                    </div>
                    <div style={{ fontSize: '0.86rem', color: 'var(--text-secondary)', marginTop: '0.3rem' }}>
                      {h.note || h.paymentMethod} · {formatShortDate(h.createdAt, lang)}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'support' && (
        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0 }}>{isAr ? 'فتح تذكرة دعم جديدة' : 'Open Support Ticket'}</h3>
            <form onSubmit={handleCreateTicket}>
              <div className="field">
                <label>{isAr ? 'عنوان المشكلة أو الاستفسار' : 'Subject'}</label>
                <input
                  className="input"
                  required
                  value={ticketTitle}
                  onChange={(e) => setTicketTitle(e.target.value)}
                />
              </div>
              <div className="field">
                <label>{isAr ? 'التفاصيل الكاملة' : 'Description'}</label>
                <textarea
                  className="textarea"
                  rows={4}
                  required
                  value={ticketDesc}
                  onChange={(e) => setTicketDesc(e.target.value)}
                />
              </div>
              <button type="submit" className="btn btn-primary" disabled={busy}>
                <Send size={16} />
                {isAr ? 'إرسال التذكرة' : 'Submit Ticket'}
              </button>
            </form>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0 }}>{isAr ? 'تذاكري ومتابعة الردود' : 'My Support Tickets'}</h3>
            <div style={{ display: 'grid', gap: '0.65rem' }}>
              {tickets.map((tkt) => (
                <div
                  key={tkt.id}
                  style={{
                    border: '1px solid var(--border-color)',
                    borderColor: activeTicketId === tkt.id ? 'var(--sy-green)' : 'var(--border-color)',
                    borderRadius: 12,
                    padding: '0.8rem',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <button
                      type="button"
                      style={{
                        background: 'none',
                        border: 0,
                        padding: 0,
                        fontFamily: 'inherit',
                        fontWeight: 800,
                        color: 'var(--text-primary)',
                        cursor: 'pointer',
                      }}
                      onClick={() => setActiveTicketId(activeTicketId === tkt.id ? null : tkt.id)}
                    >
                      {tkt.ticketNumber} — {tkt.title}
                    </button>
                    <span className="badge badge-dark">{tkt.status}</span>
                  </div>
                  <p style={{ margin: '0.35rem 0', fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
                    {tkt.description}
                  </p>

                  {activeTicketId === tkt.id && (
                    <div style={{ marginTop: '0.75rem', borderTop: '1px solid var(--border-color)', paddingTop: '0.75rem' }}>
                      {replies.map((rep) => (
                        <div key={rep.id} style={{ marginBottom: '0.5rem', fontSize: '0.88rem' }}>
                          <strong>{rep.senderName} ({rep.senderRole === 'SUPPORT' ? (isAr ? 'الدعم' : 'Support') : (isAr ? 'أنت' : 'You')}):</strong>{' '}
                          {rep.message}
                        </div>
                      ))}
                      <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.5rem' }}>
                        <input
                          className="input"
                          value={replyText}
                          onChange={(e) => setReplyText(e.target.value)}
                          placeholder={isAr ? 'اكتب ردك...' : 'Write a reply...'}
                        />
                        <button
                          type="button"
                          className="btn btn-primary"
                          onClick={() => handleSendReply(tkt)}
                          disabled={busy}
                        >
                          <Send size={15} />
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {tab === 'settings' && (
        <div className="grid-2">
          <div className="card">
            <h3 style={{ marginTop: 0 }}>{isAr ? 'تعديل الملف الشخصي' : 'Edit Profile'}</h3>
            <form onSubmit={handleSaveProfile}>
              <div className="field">
                <label>{isAr ? 'الاسم الكامل' : 'Full Name'}</label>
                <input className="input" required value={editName} onChange={(e) => setEditName(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'رقم الهاتف' : 'Phone Number'}</label>
                <input className="input" value={editPhone} onChange={(e) => setEditPhone(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'المحافظة' : 'Governorate'}</label>
                <select className="select" value={editGov} onChange={(e) => setEditGov(e.target.value)}>
                  {SYRIAN_GOVERNORATES.map((g) => (
                    <option key={g.ar} value={g.ar}>
                      {isAr ? g.ar : g.en}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label>{isAr ? 'رابط الصورة الشخصية (https)' : 'Photo URL (https)'}</label>
                <input className="input" value={editPhoto} onChange={(e) => setEditPhoto(e.target.value)} />
              </div>
              <div className="field">
                <label>{isAr ? 'نبذة قصيرة' : 'Bio'}</label>
                <textarea className="textarea" rows={2} value={editBio} onChange={(e) => setEditBio(e.target.value)} />
              </div>
              <button type="submit" className="btn btn-primary" disabled={busy}>
                {isAr ? 'حفظ التعديلات' : 'Save Changes'}
              </button>
            </form>
          </div>

          <div className="card">
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <KeyRound size={19} color="var(--sy-green)" />
              {isAr ? 'تغيير كلمة المرور' : 'Change Password'}
            </h3>
            <form onSubmit={handleChangePassword}>
              <div className="field">
                <label>{isAr ? 'كلمة المرور الحالية' : 'Current Password'}</label>
                <input
                  className="input"
                  type="password"
                  required
                  value={currentPass}
                  onChange={(e) => setCurrentPass(e.target.value)}
                />
              </div>
              <div className="field">
                <label>{isAr ? 'كلمة المرور الجديدة' : 'New Password'}</label>
                <input
                  className="input"
                  type="password"
                  required
                  value={newPass}
                  onChange={(e) => setNewPass(e.target.value)}
                />
              </div>
              <div className="field">
                <label>{isAr ? 'تأكيد كلمة المرور الجديدة' : 'Confirm New Password'}</label>
                <input
                  className="input"
                  type="password"
                  required
                  value={confirmPass}
                  onChange={(e) => setConfirmPass(e.target.value)}
                />
              </div>
              <button type="submit" className="btn btn-crimson" disabled={busy}>
                {isAr ? 'تحديث كلمة المرور' : 'Update Password'}
              </button>
            </form>
          </div>
        </div>
      )}
    </section>
  );
};
