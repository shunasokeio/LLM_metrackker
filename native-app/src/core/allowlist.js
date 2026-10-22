'use strict';

function normalizeHost(entry) {
  if (!entry) return '';
  let value = String(entry).trim().toLowerCase();
  value = value.replace(/^https?:\/\//, '');
  value = value.split('/')[0];
  if (value.startsWith('www.')) value = value.slice(4);
  return value;
}

function hostnameFromUrl(url) {
  if (!url || typeof url !== 'string') return null;
  const trimmed = url.trim();
  if (!trimmed || trimmed.startsWith('chrome://') || trimmed.startsWith('about:')
      || trimmed.startsWith('moz-extension:') || trimmed.startsWith('chrome-extension:')
      || trimmed.startsWith('edge://') || trimmed.startsWith('file:')) {
    return null;
  }
  try {
    const hostname = new URL(trimmed).hostname.toLowerCase();
    return hostname.startsWith('www.') ? hostname.slice(4) : hostname;
  } catch {
    return null;
  }
}

function urlMatchesAllowlist(url, allowlist) {
  const hostname = hostnameFromUrl(url);
  if (!hostname) return false;
  const hosts = (allowlist || []).map(normalizeHost).filter(Boolean);
  return hosts.some((host) => hostname === host || hostname.endsWith('.' + host));
}

module.exports = {
  hostnameFromUrl,
  urlMatchesAllowlist,
  normalizeHost
};
