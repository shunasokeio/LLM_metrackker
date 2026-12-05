'use strict';

const path = require('path');
const fs = require('fs');
const { run } = require('./harness');

const files = fs.readdirSync(__dirname)
  .filter((name) => name.endsWith('.test.js'))
  .sort();

for (const file of files) {
  require(path.join(__dirname, file));
}

require(path.join(__dirname, '..', '..', 'analysis', 'derive.test.js'));
require(path.join(__dirname, '..', '..', 'analysis', 'derive-android.test.js'));
require(path.join(__dirname, '..', '..', 'analysis', 'export-firestore.test.js'));
require(path.join(__dirname, '..', '..', 'android-app', 'test', 'privacy.test.js'));

run();
