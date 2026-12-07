import crypto from 'node:crypto';
import fs from 'node:fs';
import fsp from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import express from 'express';
import multer from 'multer';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const DEVELOPER_ADMIN_EMAIL = 'smadya005@gmail.com';
const FIREBASE_WEB_API_KEY =
  process.env.FIREBASE_WEB_API_KEY || 'AIzaSyBYkjYeX9sHwWIk07bE52kmkFNtFLjW0Jw';

const DEFAULT_RELEASES_DIR = path.resolve(__dirname, 'storage', 'releases');
const DEFAULT_PUBLIC_DOWNLOADS_DIR = path.resolve(__dirname, 'public', 'downloads');
const DEFAULT_PUBLIC_ASSETS_DIR = path.resolve(__dirname, 'public', 'assets');
const DEFAULT_DIST_DIR = path.resolve(__dirname, 'dist');

function formatFileSize(bytes) {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function sanitizeVersion(raw) {
  const cleaned = String(raw || '')
    .trim()
    .replace(/[^0-9A-Za-z._-]/g, '');
  return cleaned.slice(0, 24) || '1.0';
}

function isZipApkBuffer(buf) {
  return (
    Buffer.isBuffer(buf) &&
    buf.length >= 4 &&
    buf[0] === 0x50 &&
    buf[1] === 0x4b &&
    buf[2] === 0x03 &&
    buf[3] === 0x04
  );
}

async function defaultVerifyIdToken(idToken) {
  if (!idToken || typeof idToken !== 'string') return null;
  const resp = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(FIREBASE_WEB_API_KEY)}`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ idToken }),
    }
  );
  if (!resp.ok) return null;
  const data = await resp.json();
  const user = Array.isArray(data?.users) ? data.users[0] : null;
  if (!user) return null;
  return {
    uid: String(user.localId || ''),
    email: String(user.email || ''),
    emailVerified: Boolean(user.emailVerified),
  };
}

function resolveInside(baseDir, untrustedName) {
  const safeBase = path.basename(String(untrustedName || ''));
  if (!safeBase || safeBase === '.' || safeBase === '..') return null;
  const resolved = path.resolve(baseDir, safeBase);
  if (!resolved.startsWith(baseDir + path.sep)) return null;
  return resolved;
}

export function createApp(options = {}) {
  const releasesDir = path.resolve(options.releasesDir || DEFAULT_RELEASES_DIR);
  const publicDownloadsDir = path.resolve(
    options.publicDownloadsDir || DEFAULT_PUBLIC_DOWNLOADS_DIR
  );
  const publicAssetsDir = path.resolve(options.publicAssetsDir || DEFAULT_PUBLIC_ASSETS_DIR);
  const distDir = path.resolve(options.distDir || DEFAULT_DIST_DIR);
  const verifyIdToken = options.verifyIdToken || defaultVerifyIdToken;

  fs.mkdirSync(releasesDir, { recursive: true });
  fs.mkdirSync(publicDownloadsDir, { recursive: true });

  const manifestsPath = path.join(releasesDir, 'releases.json');
  const latestJsonPath = path.join(publicDownloadsDir, 'latest.json');

  // Sliding-window rate limiter for auth endpoints (in-memory per process)
  const authAttempts = new Map();
  const MAX_AUTH_ATTEMPTS = Number(options.maxAuthAttempts || 8);
  const AUTH_WINDOW_MS = Number(options.authWindowMs || 10 * 60 * 1000);

  function readReleases() {
    try {
      if (fs.existsSync(manifestsPath)) {
        const parsed = JSON.parse(fs.readFileSync(manifestsPath, 'utf8'));
        if (Array.isArray(parsed)) return parsed;
      }
      if (fs.existsSync(latestJsonPath)) {
        const latest = JSON.parse(fs.readFileSync(latestJsonPath, 'utf8'));
        if (latest && typeof latest === 'object') return [latest];
      }
    } catch {
      // Fallback to empty if corrupted
    }
    return [];
  }

  function writeReleases(releases) {
    const sorted = [...releases].sort(
      (a, b) => Number(b.versionCode || 0) - Number(a.versionCode || 0)
    );
    fs.writeFileSync(manifestsPath, JSON.stringify(sorted, null, 2), 'utf8');
    if (sorted[0]) {
      fs.writeFileSync(latestJsonPath, JSON.stringify(sorted[0], null, 2), 'utf8');
      const distLatest = path.join(distDir, 'downloads', 'latest.json');
      if (fs.existsSync(path.join(distDir, 'downloads'))) {
        fs.writeFileSync(distLatest, JSON.stringify(sorted[0], null, 2), 'utf8');
      }
    }
    return sorted;
  }

  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);

  app.use((req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    res.setHeader('X-Frame-Options', 'DENY');
    res.setHeader('Cross-Origin-Opener-Policy', 'same-origin-allow-popups');
    next();
  });

  app.use(express.json({ limit: '1mb' }));

  const upload = multer({
    storage: multer.memoryStorage(),
    limits: {
      fileSize: 120 * 1024 * 1024, // 120 MB APK limit
      files: 1,
    },
  });

  app.get('/api/health', (_req, res) => {
    const releases = readReleases();
    res.json({
      ok: true,
      service: 'thawra-plus-web',
      latestVersion: releases[0]?.versionName || '1.0',
      releasesCount: releases.length,
    });
  });

  app.post('/api/auth/rate-check', (req, res) => {
    const ip = String(req.ip || req.socket?.remoteAddress || 'unknown');
    const action = String(req.body?.action || 'login').slice(0, 32);
    const key = `${ip}:${action}`;
    const now = Date.now();
    const history = (authAttempts.get(key) || []).filter((ts) => now - ts < AUTH_WINDOW_MS);

    if (req.body?.success === true) {
      authAttempts.delete(key);
      return res.json({ allowed: true, remaining: MAX_AUTH_ATTEMPTS });
    }

    if (history.length >= MAX_AUTH_ATTEMPTS) {
      const oldest = history[0];
      const retryAfterSec = Math.max(1, Math.ceil((AUTH_WINDOW_MS - (now - oldest)) / 1000));
      res.setHeader('Retry-After', String(retryAfterSec));
      return res.status(429).json({
        allowed: false,
        retryAfterSec,
        message: 'Too many authentication attempts. Please wait before trying again.',
      });
    }

    if (req.body?.recordFailure === true) {
      history.push(now);
      authAttempts.set(key, history);
    }

    return res.json({
      allowed: true,
      remaining: Math.max(0, MAX_AUTH_ATTEMPTS - history.length),
    });
  });

  app.get('/api/apk/latest', (_req, res) => {
    const releases = readReleases();
    const latest = releases[0];
    if (!latest) {
      return res.status(404).json({ error: 'No APK release available yet.' });
    }
    return res.json(latest);
  });

  app.get('/api/apk/releases', (_req, res) => {
    return res.json({ releases: readReleases() });
  });

  function handleApkDownload(req, res) {
    const releases = readReleases();
    const requestedName = req.params.fileName;
    const targetRelease = requestedName
      ? releases.find((r) => r.fileName === path.basename(requestedName))
      : releases[0];

    const fileName = targetRelease?.fileName || (requestedName ? path.basename(requestedName) : '');
    const resolved =
      resolveInside(releasesDir, fileName) || resolveInside(publicDownloadsDir, fileName);

    const diskPath =
      resolved && fs.existsSync(resolved)
        ? resolved
        : resolveInside(publicDownloadsDir, fileName);

    if (!diskPath || !fs.existsSync(diskPath) || !diskPath.toLowerCase().endsWith('.apk')) {
      return res.status(404).json({ error: 'APK file not found.' });
    }

    const stat = fs.statSync(diskPath);
    res.setHeader('Content-Type', 'application/vnd.android.package-archive');
    res.setHeader(
      'Content-Disposition',
      `attachment; filename="${path.basename(diskPath)}"`
    );
    res.setHeader('Content-Length', String(stat.size));
    if (targetRelease?.sha256) {
      res.setHeader('X-Content-SHA256', String(targetRelease.sha256));
    }
    res.setHeader('Cache-Control', 'no-cache');

    const stream = fs.createReadStream(diskPath);
    stream.on('error', () => {
      if (!res.headersSent) {
        res.status(500).json({ error: 'Failed to stream APK file.' });
      }
    });
    return stream.pipe(res);
  }

  app.get('/api/apk/download', handleApkDownload);
  app.get('/api/apk/download/:fileName', handleApkDownload);

  app.post('/api/apk/upload', upload.single('apk'), async (req, res) => {
    try {
      const authHeader = String(req.headers.authorization || '');
      const match = authHeader.match(/^Bearer\s+(.+)$/i);
      if (!match) {
        return res.status(401).json({ error: 'Missing Firebase Bearer token.' });
      }
      const verified = await verifyIdToken(match[1].trim());
      if (!verified) {
        return res.status(401).json({ error: 'Invalid or expired Firebase ID token.' });
      }
      if (
        verified.email.toLowerCase() !== DEVELOPER_ADMIN_EMAIL ||
        verified.emailVerified !== true
      ) {
        return res.status(403).json({ error: 'Developer administrator privileges required.' });
      }

      const file = req.file;
      if (!file || !file.buffer) {
        return res.status(400).json({ error: 'APK file field "apk" is required.' });
      }
      if (!String(file.originalname || '').toLowerCase().endsWith('.apk')) {
        return res.status(400).json({ error: 'Uploaded file must have a .apk extension.' });
      }
      if (file.buffer.length < 1024 || !isZipApkBuffer(file.buffer)) {
        return res
          .status(400)
          .json({ error: 'Invalid APK package: missing Android APK ZIP signature.' });
      }

      const versionName = sanitizeVersion(req.body?.versionName || '1.1');
      const versionCode = Math.max(1, parseInt(String(req.body?.versionCode || '2'), 10) || 2);
      const releaseNotesAr = String(req.body?.releaseNotesAr || '').trim().slice(0, 1500);
      const releaseNotesEn = String(req.body?.releaseNotesEn || '').trim().slice(0, 1500);
      const minAndroidVersion = String(req.body?.minAndroidVersion || 'Android 8.0+')
        .trim()
        .slice(0, 40);

      const safeFileName = `thawra-plus-v${versionName}.apk`;
      const targetStoragePath = resolveInside(releasesDir, safeFileName);
      const targetPublicPath = resolveInside(publicDownloadsDir, safeFileName);
      if (!targetStoragePath || !targetPublicPath) {
        return res.status(400).json({ error: 'Invalid version filename.' });
      }

      const sha256 = crypto.createHash('sha256').update(file.buffer).digest('hex');
      await fsp.writeFile(targetStoragePath, file.buffer);
      await fsp.writeFile(targetPublicPath, file.buffer);

      const distDownloadsDir = path.join(distDir, 'downloads');
      if (fs.existsSync(distDownloadsDir)) {
        const distApkPath = resolveInside(distDownloadsDir, safeFileName);
        if (distApkPath) await fsp.writeFile(distApkPath, file.buffer);
      }

      const nowIso = new Date().toISOString();
      const newRelease = {
        id: `rel_v${versionName.replace(/[^A-Za-z0-9]/g, '_')}_${versionCode}`,
        versionName,
        versionCode,
        packageName: 'com.aistudio.thawraplus.syqrmz',
        fileName: safeFileName,
        fileSizeBytes: file.buffer.length,
        fileSizeReadable: formatFileSize(file.buffer.length),
        sha256,
        downloadUrl: `/api/apk/download/${safeFileName}`,
        staticDownloadUrl: `/downloads/${safeFileName}`,
        releaseNotesAr: releaseNotesAr || `تحديث ثورة بلس الإصدار ${versionName}`,
        releaseNotesEn: releaseNotesEn || `THAWRA PLUS update v${versionName}`,
        minAndroidVersion,
        updatedAt: nowIso,
        uploadedBy: verified.email,
        isLatest: true,
      };

      const existing = readReleases().map((item) => ({ ...item, isLatest: false }));
      const filtered = existing.filter((item) => item.fileName !== safeFileName);
      const updated = writeReleases([newRelease, ...filtered]);

      return res.status(201).json({
        release: newRelease,
        releases: updated,
      });
    } catch (err) {
      return res.status(500).json({
        error: err instanceof Error ? err.message : 'APK upload failed.',
      });
    }
  });

  if (fs.existsSync(publicAssetsDir)) {
    app.use('/assets', express.static(publicAssetsDir, { maxAge: '7d' }));
  }
  if (fs.existsSync(publicDownloadsDir)) {
    app.use(
      '/downloads',
      express.static(publicDownloadsDir, {
        setHeaders: (res, filePath) => {
          if (filePath.endsWith('.apk')) {
            res.setHeader('Content-Type', 'application/vnd.android.package-archive');
            res.setHeader(
              'Content-Disposition',
              `attachment; filename="${path.basename(filePath)}"`
            );
          }
        },
      })
    );
  }
  if (fs.existsSync(distDir)) {
    app.use(express.static(distDir, { index: false }));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  return app;
}

const isMainModule =
  process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isMainModule) {
  const port = Number(process.env.PORT || 8080);
  const app = createApp();
  app.listen(port, '0.0.0.0', () => {
    console.log(`THAWRA PLUS Official Web Server running on http://0.0.0.0:${port}`);
  });
}
