'use strict';

const fs = require('fs');
const path = require('path');

const root = __dirname;
const src = path.join(root, 'src');
const dest = path.join(root, 'build', 'firefox');

function copyDir(from, to) {
  fs.mkdirSync(to, { recursive: true });
  for (const entry of fs.readdirSync(from, { withFileTypes: true })) {
    const fromPath = path.join(from, entry.name);
    const toPath = path.join(to, entry.name);
    if (entry.isDirectory()) copyDir(fromPath, toPath);
    else fs.copyFileSync(fromPath, toPath);
  }
}

fs.rmSync(dest, { recursive: true, force: true });
copyDir(src, dest);
fs.copyFileSync(path.join(root, 'manifests', 'firefox.json'), path.join(dest, 'manifest.json'));
console.log('Wrote extension/build/firefox');
