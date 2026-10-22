'use strict';

const assert = require('assert');

const tests = [];
let currentSuite = '';

function describe(name, fn) {
  const previous = currentSuite;
  currentSuite = name;
  fn();
  currentSuite = previous;
}

function it(name, fn) {
  const full = currentSuite ? `${currentSuite} — ${name}` : name;
  tests.push({ name: full, fn });
}

async function run() {
  let failed = 0;
  for (const test of tests) {
    try {
      await test.fn();
      console.log(`ok  ${test.name}`);
    } catch (err) {
      failed += 1;
      console.log(`not ok  ${test.name}`);
      console.error(err && err.stack ? err.stack : err);
    }
  }
  console.log(`${tests.length - failed}/${tests.length} passed`);
  if (failed) process.exit(1);
}

module.exports = { describe, it, assert, run };
