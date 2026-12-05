'use strict';

const crypto = require('crypto');
const fs = require('fs');
const https = require('https');
const path = require('path');

const PAGE_MAX = 250;
const DEFAULT_MAX_READS = 40000;
const PHASES = ['events', 'batches', 'users'];

function parseArgs(argv) {
  const args = {
    key: null,
    out: null,
    state: null,
    maxReads: DEFAULT_MAX_READS,
    reset: false
  };
  for (let i = 2; i < argv.length; i += 1) {
    const key = argv[i];
    if (key === '--reset') args.reset = true;
    else if (key === '--key') args.key = argv[++i];
    else if (key === '--out') args.out = argv[++i];
    else if (key === '--state') args.state = argv[++i];
    else if (key === '--max-reads') args.maxReads = Number(argv[++i]);
  }
  return args;
}

function defaultKeyPath(repo) {
  const dir = path.join(repo, 'native-app', 'data');
  if (!fs.existsSync(dir)) return null;
  const name = fs.readdirSync(dir).find((entry) => entry.includes('firebase-adminsdk') && entry.endsWith('.json'));
  return name ? path.join(dir, name) : null;
}

function decodeFirestoreValue(value) {
  if (!value || typeof value !== 'object') return null;
  if (Object.prototype.hasOwnProperty.call(value, 'nullValue')) return null;
  if (Object.prototype.hasOwnProperty.call(value, 'stringValue')) return value.stringValue;
  if (Object.prototype.hasOwnProperty.call(value, 'booleanValue')) return value.booleanValue;
  if (Object.prototype.hasOwnProperty.call(value, 'integerValue')) return Number(value.integerValue);
  if (Object.prototype.hasOwnProperty.call(value, 'doubleValue')) return value.doubleValue;
  if (Object.prototype.hasOwnProperty.call(value, 'timestampValue')) return value.timestampValue;
  if (Object.prototype.hasOwnProperty.call(value, 'mapValue')) {
    const fields = (value.mapValue && value.mapValue.fields) || {};
    const out = {};
    for (const [key, nested] of Object.entries(fields)) out[key] = decodeFirestoreValue(nested);
    return out;
  }
  if (Object.prototype.hasOwnProperty.call(value, 'arrayValue')) {
    const values = (value.arrayValue && value.arrayValue.values) || [];
    return values.map(decodeFirestoreValue);
  }
  return null;
}

function plainDocument(doc) {
  const fields = decodeFirestoreValue({ mapValue: { fields: doc.fields || {} } }) || {};
  fields._id = doc.name.split('/').pop();
  fields._path = doc.name;
  return fields;
}

function pageLimit(remaining, pageMax = PAGE_MAX) {
  if (remaining < 1) return 0;
  return Math.min(pageMax, remaining);
}

function nextPhase(phase) {
  const index = PHASES.indexOf(phase);
  if (index < 0 || index + 1 >= PHASES.length) return 'done';
  return PHASES[index + 1];
}

function request(url, options) {
  return new Promise((resolve, reject) => {
    const target = new URL(url);
    const req = https.request({
      method: options.method,
      hostname: target.hostname,
      path: `${target.pathname}${target.search}`,
      headers: options.headers
    }, (res) => {
      const chunks = [];
      res.on('data', (chunk) => chunks.push(chunk));
      res.on('end', () => {
        const text = Buffer.concat(chunks).toString('utf8');
        let json = null;
        try {
          json = text ? JSON.parse(text) : null;
        } catch {
          json = null;
        }
        resolve({ status: res.statusCode, json, text });
      });
    });
    req.on('error', reject);
    if (options.body) req.write(options.body);
    req.end();
  });
}

function base64url(value) {
  return Buffer.from(value).toString('base64').replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');
}

async function accessToken(serviceAccount) {
  const now = Math.floor(Date.now() / 1000);
  const header = base64url(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const claim = base64url(JSON.stringify({
    iss: serviceAccount.client_email,
    scope: 'https://www.googleapis.com/auth/datastore',
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600
  }));
  const unsigned = `${header}.${claim}`;
  const signer = crypto.createSign('RSA-SHA256');
  signer.update(unsigned);
  const signature = signer.sign(serviceAccount.private_key).toString('base64')
    .replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_');
  const body = `grant_type=${encodeURIComponent('urn:ietf:params:oauth:grant-type:jwt-bearer')}&assertion=${unsigned}.${signature}`;
  const response = await request('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      'Content-Length': Buffer.byteLength(body)
    },
    body
  });
  if (!response.json || !response.json.access_token) {
    throw new Error(`Auth failed (${response.status})`);
  }
  return response.json.access_token;
}

function queryBody(phase, cursor, limit) {
  const from = phase === 'users'
    ? [{ collectionId: 'users' }]
    : [{ collectionId: phase, allDescendants: true }];
  const structuredQuery = {
    from,
    orderBy: [{ field: { fieldPath: '__name__' }, direction: 'ASCENDING' }],
    limit
  };
  if (cursor) {
    structuredQuery.startAt = {
      values: [{ referenceValue: cursor }],
      before: false
    };
  }
  return { structuredQuery };
}

async function runQuery(projectId, token, phase, cursor, limit) {
  const url = `https://firestore.googleapis.com/v1/projects/${projectId}/databases/(default)/documents:runQuery`;
  const body = JSON.stringify(queryBody(phase, cursor, limit));
  const response = await request(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      'Content-Length': Buffer.byteLength(body)
    },
    body
  });
  return response;
}

function loadState(file) {
  if (!fs.existsSync(file)) {
    return { phase: 'events', cursor: null, documents: 0 };
  }
  return JSON.parse(fs.readFileSync(file, 'utf8'));
}

function saveState(file, state) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `${JSON.stringify(state, null, 2)}\n`);
}

async function main() {
  const repo = path.join(__dirname, '..');
  const args = parseArgs(process.argv);
  const keyPath = args.key || defaultKeyPath(repo);
  const outPath = args.out || path.join(repo, 'native-app', 'data', 'firestore-export.ndjson');
  const statePath = args.state || path.join(repo, 'native-app', 'data', 'firestore-export-state.json');
  if (!keyPath || !fs.existsSync(keyPath)) {
    console.error('Usage: node analysis/export-firestore.js --key <admin.json> [--max-reads 40000] [--reset]');
    process.exit(1);
  }
  if (!Number.isFinite(args.maxReads) || args.maxReads < 1) {
    console.error('--max-reads must be a positive number');
    process.exit(1);
  }
  if (args.reset) {
    for (const file of [outPath, statePath]) {
      if (fs.existsSync(file)) fs.unlinkSync(file);
    }
  }
  const serviceAccount = JSON.parse(fs.readFileSync(keyPath, 'utf8'));
  const token = await accessToken(serviceAccount);
  const state = loadState(statePath);
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  const out = fs.createWriteStream(outPath, { flags: 'a' });
  let reads = 0;
  let wrote = 0;

  function writeLine(line) {
    return new Promise((resolve, reject) => {
      const onError = (error) => reject(error);
      out.once('error', onError);
      if (out.write(line)) {
        out.removeListener('error', onError);
        resolve();
      } else {
        out.once('drain', () => {
          out.removeListener('error', onError);
          resolve();
        });
      }
    });
  }

  function finish(code, message) {
    out.end(() => {
      saveState(statePath, state);
      console.log(message);
      process.exit(code);
    });
  }

  while (state.phase !== 'done' && reads < args.maxReads) {
    const limit = pageLimit(args.maxReads - reads);
    const response = await runQuery(serviceAccount.project_id, token, state.phase, state.cursor, limit);
    if (response.status === 429) {
      finish(2, `Quota still blocked after ${wrote} documents this run. Run the same command again after the daily reset.`);
      return;
    }
    if (response.status !== 200 || !Array.isArray(response.json)) {
      const detail = response.json && response.json.error ? response.json.error.message : response.status;
      finish(1, `Export stopped: ${detail}`);
      return;
    }
    const docs = response.json.map((row) => row.document).filter(Boolean);
    reads += docs.length > 0 ? docs.length : 1;
    if (docs.length === 0) {
      state.phase = nextPhase(state.phase);
      state.cursor = null;
      continue;
    }
    for (const doc of docs) {
      await writeLine(`${JSON.stringify(plainDocument(doc))}\n`);
      wrote += 1;
      state.documents += 1;
    }
    state.cursor = docs[docs.length - 1].name;
    saveState(statePath, state);
    if (docs.length < limit) {
      state.phase = nextPhase(state.phase);
      state.cursor = null;
      saveState(statePath, state);
    }
  }

  const remaining = state.phase === 'done'
    ? 'Export is complete.'
    : `Stopped at ${args.maxReads} reads with more documents left. Run the same command again after the daily quota resets.`;
  finish(0, `Wrote ${wrote} documents this run (${state.documents} total) to ${outPath}. ${remaining}`);
}

if (require.main === module) {
  main().catch((error) => {
    console.error(error.message || error);
    process.exit(1);
  });
}

module.exports = {
  decodeFirestoreValue,
  plainDocument,
  pageLimit,
  nextPhase,
  queryBody,
  PHASES,
  PAGE_MAX,
  DEFAULT_MAX_READS
};
