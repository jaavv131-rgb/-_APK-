import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { createApp } from './server.mjs';

function startTestServer(options = {}) {
  const app = createApp(options);
  return new Promise((resolve) => {
    const server = app.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({
        server,
        baseUrl: `http://127.0.0.1:${addr.port}`,
      });
    });
  });
}

test('Health and latest APK endpoints serve real v1.0 APK metadata', async () => {
  const { server, baseUrl } = await startTestServer();
  try {
    const healthRes = await fetch(`${baseUrl}/api/health`);
    assert.equal(healthRes.status, 200);
    const health = await healthRes.json();
    assert.equal(health.ok, true);
    assert.equal(health.service, 'thawra-plus-web');

    const latestRes = await fetch(`${baseUrl}/api/apk/latest`);
    assert.equal(latestRes.status, 200);
    const latest = await latestRes.json();
    assert.equal(latest.versionName, '1.0');
    assert.ok(latest.fileSizeBytes > 10_000_000, 'Real compiled APK must exceed 10MB');
    assert.match(latest.sha256, /^[0-9a-f]{64}$/);
  } finally {
    await new Promise((r) => server.close(r));
  }
});

test('APK download streams the exact binary APK with matching SHA-256 and APK headers', async () => {
  const { server, baseUrl } = await startTestServer();
  try {
    const latestRes = await fetch(`${baseUrl}/api/apk/latest`);
    const latest = await latestRes.json();

    const dlRes = await fetch(`${baseUrl}/api/apk/download`);
    assert.equal(dlRes.status, 200);
    assert.equal(dlRes.headers.get('content-type'), 'application/vnd.android.package-archive');
    assert.match(dlRes.headers.get('content-disposition') || '', /thawra-plus-v1\.0\.apk/);

    const arrayBuf = await dlRes.arrayBuffer();
    const buf = Buffer.from(arrayBuf);
    const digest = crypto.createHash('sha256').update(buf).digest('hex');
    assert.equal(digest, latest.sha256);
    assert.equal(buf.length, latest.fileSizeBytes);
    assert.equal(buf[0], 0x50); // P
    assert.equal(buf[1], 0x4b); // K

    const traversalRes = await fetch(`${baseUrl}/api/apk/download/..%2Fpackage.json`);
    assert.equal(traversalRes.status, 404);
  } finally {
    await new Promise((r) => server.close(r));
  }
});

test('Auth rate-check locks out after excessive failed attempts', async () => {
  const { server, baseUrl } = await startTestServer({ maxAuthAttempts: 3, authWindowMs: 60000 });
  try {
    for (let i = 0; i < 3; i += 1) {
      const r = await fetch(`${baseUrl}/api/auth/rate-check`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ action: 'login', recordFailure: true }),
      });
      assert.equal(r.status, 200);
    }
    const blocked = await fetch(`${baseUrl}/api/auth/rate-check`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action: 'login', recordFailure: true }),
    });
    assert.equal(blocked.status, 429);
    const json = await blocked.json();
    assert.equal(json.allowed, false);
    assert.ok(json.retryAfterSec >= 1);
  } finally {
    await new Promise((r) => server.close(r));
  }
});

test('Developer APK upload enforces Firebase token, developer email, and APK ZIP header', async () => {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'thawra-apk-test-'));
  const relDir = path.join(tmpDir, 'releases');
  const pubDir = path.join(tmpDir, 'downloads');

  const { server, baseUrl } = await startTestServer({
    releasesDir: relDir,
    publicDownloadsDir: pubDir,
    verifyIdToken: async (token) => {
      if (token === 'dev-token') {
        return { uid: 'dev1', email: 'smadya005@gmail.com', emailVerified: true };
      }
      if (token === 'user-token') {
        return { uid: 'u1', email: 'citizen@syria.org', emailVerified: true };
      }
      return null;
    },
  });

  try {
    // 1. Unauthenticated -> 401
    const unauth = await fetch(`${baseUrl}/api/apk/upload`, { method: 'POST' });
    assert.equal(unauth.status, 401);

    // 2. Non-developer -> 403
    const formNonDev = new FormData();
    const fakeApk = Buffer.concat([Buffer.from([0x50, 0x4b, 0x03, 0x04]), Buffer.alloc(2048, 7)]);
    formNonDev.append('apk', new Blob([fakeApk]), 'update.apk');
    const nonDevRes = await fetch(`${baseUrl}/api/apk/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer user-token' },
      body: formNonDev,
    });
    assert.equal(nonDevRes.status, 403);

    // 3. Invalid non-ZIP payload by developer -> 400
    const badForm = new FormData();
    badForm.append('apk', new Blob([Buffer.alloc(2048, 65)]), 'fake.apk');
    const badRes = await fetch(`${baseUrl}/api/apk/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer dev-token' },
      body: badForm,
    });
    assert.equal(badRes.status, 400);

    // 4. Valid APK uploaded by verified developer -> 201 + SHA256 verified
    const okForm = new FormData();
    okForm.append('versionName', '1.1');
    okForm.append('versionCode', '2');
    okForm.append('releaseNotesAr', 'إصدار تجريبي');
    okForm.append('apk', new Blob([fakeApk]), 'thawra-plus-v1.1.apk');
    const okRes = await fetch(`${baseUrl}/api/apk/upload`, {
      method: 'POST',
      headers: { Authorization: 'Bearer dev-token' },
      body: okForm,
    });
    assert.equal(okRes.status, 201);
    const created = await okRes.json();
    assert.equal(created.release.versionName, '1.1');
    assert.equal(
      created.release.sha256,
      crypto.createHash('sha256').update(fakeApk).digest('hex')
    );
  } finally {
    await new Promise((r) => server.close(r));
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
});
