import React, { useState } from 'react';
import {
  createUserWithEmailAndPassword,
  sendEmailVerification,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signInWithPopup,
  updateProfile,
} from 'firebase/auth';
import { Eye, EyeOff, KeyRound, LogIn, Mail, Phone, ShieldAlert, UserPlus } from 'lucide-react';
import { auth, ensureUserProfileInitialized, googleProvider } from '../lib/firebase';
import { SYRIAN_GOVERNORATES } from '../lib/i18n';
import { Lang } from '../types';

interface AuthSectionProps {
  lang: Lang;
  onSuccess: () => void;
}

export const AuthSection: React.FC<AuthSectionProps> = ({ lang, onSuccess }) => {
  const isAr = lang === 'ar';
  const [mode, setMode] = useState<'login' | 'register' | 'forgot'>('login');

  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('+963');
  const [governorate, setGovernorate] = useState('درعا');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [acceptTerms, setAcceptTerms] = useState(true);
  const [showPass, setShowPass] = useState(false);

  const [busy, setBusy] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [infoMsg, setInfoMsg] = useState('');

  const checkServerRateLimit = async (recordFailure = false, success = false) => {
    try {
      const resp = await fetch('/api/auth/rate-check', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: mode, recordFailure, success }),
      });
      if (resp.status === 429) {
        const data = await resp.json();
        return data.retryAfterSec || 60;
      }
    } catch {
      // Static hosting mode without Express sidecar continues directly via Firebase Auth rate controls
    }
    return 0;
  };

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');
    const retryWait = await checkServerRateLimit(false, false);
    if (retryWait > 0) {
      setErrorMsg(
        isAr
          ? `تم تقييد محاولات الدخول مؤقتًا للحماية. انتظر ${retryWait} ثانية.`
          : `Too many login attempts. Please wait ${retryWait}s.`
      );
      return;
    }

    setBusy(true);
    try {
      const cred = await signInWithEmailAndPassword(auth, email.trim(), password);
      await checkServerRateLimit(false, true);
      await ensureUserProfileInitialized(cred.user);
      onSuccess();
    } catch (err) {
      await checkServerRateLimit(true, false);
      const code = (err as { code?: string })?.code || '';
      if (code === 'auth/invalid-credential' || code === 'auth/wrong-password' || code === 'auth/user-not-found') {
        setErrorMsg(isAr ? 'البريد الإلكتروني أو كلمة المرور غير صحيحة.' : 'Invalid email or password.');
      } else if (code === 'auth/too-many-requests') {
        setErrorMsg(isAr ? 'محاولات متكررة كثيرة؛ يرجى الانتظار قليلًا.' : 'Too many attempts; try again shortly.');
      } else {
        setErrorMsg(err instanceof Error ? err.message : 'Login failed.');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');

    if (fullName.trim().length < 2) {
      setErrorMsg(isAr ? 'يرجى إدخال الاسم الكامل.' : 'Please enter your full name.');
      return;
    }
    if (!email.includes('@')) {
      setErrorMsg(isAr ? 'يرجى إدخال بريد إلكتروني صحيح.' : 'Please enter a valid email.');
      return;
    }
    if (password.length < 6) {
      setErrorMsg(isAr ? 'كلمة المرور يجب أن تكون 6 أحرف على الأقل.' : 'Password must be at least 6 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMsg(isAr ? 'كلمتا المرور غير متطابقتين.' : 'Passwords do not match.');
      return;
    }
    if (!acceptTerms) {
      setErrorMsg(isAr ? 'يجب الموافقة على شروط الاستخدام.' : 'Please accept the terms of service.');
      return;
    }

    setBusy(true);
    try {
      const cred = await createUserWithEmailAndPassword(auth, email.trim(), password);
      await updateProfile(cred.user, { displayName: fullName.trim() });
      await sendEmailVerification(cred.user).catch(() => {});
      await ensureUserProfileInitialized(cred.user, {
        displayName: fullName.trim(),
        phoneNumber: phoneNumber.trim(),
        governorate,
        termsAccepted: true,
      });
      onSuccess();
    } catch (err) {
      const code = (err as { code?: string })?.code || '';
      if (code === 'auth/email-already-in-use') {
        setErrorMsg(
          isAr
            ? 'يوجد حساب مسجل بهذا البريد مسبقًا على التطبيق أو الموقع. سجّل الدخول مباشرة.'
            : 'An account already exists with this email. Please sign in instead.'
        );
      } else {
        setErrorMsg(err instanceof Error ? err.message : 'Registration failed.');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleGoogleSignIn = async () => {
    setErrorMsg('');
    setInfoMsg('');
    setBusy(true);
    try {
      const cred = await signInWithPopup(auth, googleProvider);
      await ensureUserProfileInitialized(cred.user);
      onSuccess();
    } catch (err) {
      setErrorMsg(
        err instanceof Error
          ? err.message
          : isAr
            ? 'تعذر إتمام تسجيل الدخول عبر Google.'
            : 'Google Sign-In failed.'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleForgotPassword = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg('');
    setInfoMsg('');
    if (!email.includes('@')) {
      setErrorMsg(isAr ? 'أدخل البريد الإلكتروني لإرسال رابط الاستعادة.' : 'Enter your email address.');
      return;
    }
    setBusy(true);
    try {
      await sendPasswordResetEmail(auth, email.trim());
      setInfoMsg(
        isAr
          ? 'تم إرسال رابط إعادة تعيين كلمة المرور إلى بريدك الإلكتروني بنجاح.'
          : 'Password reset link has been sent to your email address.'
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Reset failed.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="section container" style={{ maxWidth: 560 }}>
      <div className="card">
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem', marginBottom: '1.25rem' }}>
          <img
            src="/assets/ic_thawra_logo.jpg"
            alt="تورة AI"
            style={{ width: 52, height: 52, borderRadius: 14, border: '2px solid var(--sy-green)' }}
          />
          <div>
            <h2 style={{ margin: 0, fontWeight: 900 }}>
              {mode === 'login'
                ? isAr ? 'تسجيل الدخول إلى تورة AI' : 'Sign In to تورة AI'
                : mode === 'register'
                  ? isAr ? 'إنشاء حساب موحّد جديد' : 'Create Unified Account'
                  : isAr ? 'استعادة كلمة المرور' : 'Recover Password'}
            </h2>
            <p style={{ margin: 0, fontSize: '0.86rem', color: 'var(--text-secondary)' }}>
              {isAr
                ? 'نفس الحساب يعمل مباشرة على الموقع وتطبيق الأندرويد'
                : 'One account works seamlessly across Web and Android'}
            </p>
          </div>
        </div>

        <div className="tabs">
          <button
            type="button"
            className={`tab-pill ${mode === 'login' ? 'active' : ''}`}
            onClick={() => {
              setMode('login');
              setErrorMsg('');
              setInfoMsg('');
            }}
          >
            <LogIn size={15} />
            {isAr ? 'دخول' : 'Sign In'}
          </button>
          <button
            type="button"
            className={`tab-pill ${mode === 'register' ? 'active' : ''}`}
            onClick={() => {
              setMode('register');
              setErrorMsg('');
              setInfoMsg('');
            }}
          >
            <UserPlus size={15} />
            {isAr ? 'حساب جديد' : 'Register'}
          </button>
          <button
            type="button"
            className={`tab-pill ${mode === 'forgot' ? 'active' : ''}`}
            onClick={() => {
              setMode('forgot');
              setErrorMsg('');
              setInfoMsg('');
            }}
          >
            <KeyRound size={15} />
            {isAr ? 'نسيت كلمة المرور' : 'Reset'}
          </button>
        </div>

        {errorMsg && (
          <div className="alert alert-error">
            <ShieldAlert size={18} style={{ flexShrink: 0, marginTop: 2 }} />
            <span>{errorMsg}</span>
          </div>
        )}
        {infoMsg && <div className="alert alert-success">{infoMsg}</div>}

        {mode === 'login' && (
          <form onSubmit={handleLogin}>
            <div className="field">
              <label>{isAr ? 'البريد الإلكتروني' : 'Email'}</label>
              <input
                className="input"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="name@example.com"
              />
            </div>

            <div className="field">
              <label>{isAr ? 'كلمة المرور' : 'Password'}</label>
              <div style={{ display: 'flex', gap: '0.4rem' }}>
                <input
                  className="input"
                  type={showPass ? 'text' : 'password'}
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  className="btn-icon"
                  aria-label="Toggle password"
                  onClick={() => setShowPass((v) => !v)}
                >
                  {showPass ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </div>

            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={busy}>
              <LogIn size={18} />
              {busy ? (isAr ? 'جاري الدخول...' : 'Signing in...') : isAr ? 'تسجيل الدخول' : 'Sign In'}
            </button>
          </form>
        )}

        {mode === 'register' && (
          <form onSubmit={handleRegister}>
            <div className="field">
              <label>{isAr ? 'الاسم الكامل' : 'Full Name'}</label>
              <input
                className="input"
                type="text"
                required
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
              />
            </div>

            <div className="field">
              <label>{isAr ? 'البريد الإلكتروني' : 'Email'}</label>
              <input
                className="input"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="name@example.com"
              />
            </div>

            <div className="grid-2">
              <div className="field">
                <label>
                  <Phone size={13} style={{ display: 'inline', marginInlineEnd: 4 }} />
                  {isAr ? 'رقم الهاتف' : 'Phone'}
                </label>
                <input
                  className="input"
                  type="tel"
                  value={phoneNumber}
                  onChange={(e) => setPhoneNumber(e.target.value)}
                  placeholder="+963..."
                />
              </div>

              <div className="field">
                <label>{isAr ? 'المحافظة' : 'Governorate'}</label>
                <select
                  className="select"
                  value={governorate}
                  onChange={(e) => setGovernorate(e.target.value)}
                >
                  {SYRIAN_GOVERNORATES.map((g) => (
                    <option key={g.ar} value={g.ar}>
                      {isAr ? g.ar : g.en}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="field">
              <label>{isAr ? 'كلمة المرور' : 'Password'}</label>
              <div style={{ display: 'flex', gap: '0.4rem' }}>
                <input
                  className="input"
                  type={showPass ? 'text' : 'password'}
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                />
                <button
                  type="button"
                  className="btn-icon"
                  aria-label="Toggle password"
                  onClick={() => setShowPass((v) => !v)}
                >
                  {showPass ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </div>

            <div className="field">
              <label>{isAr ? 'تأكيد كلمة المرور' : 'Confirm Password'}</label>
              <input
                className="input"
                type={showPass ? 'text' : 'password'}
                required
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </div>

            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginBottom: '1rem', fontSize: '0.9rem' }}>
              <input
                type="checkbox"
                checked={acceptTerms}
                onChange={(e) => setAcceptTerms(e.target.checked)}
              />
              <span>
                {isAr
                  ? 'أوافق على شروط الاستخدام وسياسة حماية البيانات لتطبيق تورة AI'
                  : 'I agree to تورة AI terms of use & privacy policy'}
              </span>
            </label>

            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={busy}>
              <UserPlus size={18} />
              {busy ? (isAr ? 'جاري الإنشاء...' : 'Creating account...') : isAr ? 'إنشاء الحساب' : 'Create Account'}
            </button>
          </form>
        )}

        {mode === 'forgot' && (
          <form onSubmit={handleForgotPassword}>
            <div className="field">
              <label>{isAr ? 'البريد الإلكتروني المسجل' : 'Registered Email'}</label>
              <input
                className="input"
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </div>
            <button type="submit" className="btn btn-primary" style={{ width: '100%' }} disabled={busy}>
              <Mail size={18} />
              {isAr ? 'إرسال رابط الاستعادة' : 'Send Reset Email'}
            </button>
          </form>
        )}

        {mode !== 'forgot' && (
          <>
            <div style={{ textAlign: 'center', margin: '1rem 0', color: 'var(--text-secondary)', fontSize: '0.85rem' }}>
              {isAr ? 'أو المتابعة السريعة عبر' : 'Or continue with'}
            </div>
            <button
              type="button"
              className="btn btn-outline"
              style={{ width: '100%' }}
              disabled={busy}
              onClick={handleGoogleSignIn}
            >
              Google Sign-In
            </button>
          </>
        )}
      </div>
    </section>
  );
};
