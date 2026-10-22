'use strict';

/**
 * Global input listeners.
 *
 * PRIVACY INVARIANT: hook payloads can identify keys, mouse buttons, and
 * cursor coordinates. This module never reads, stores, stringifies, or logs
 * those payloads. Only Date.now() is forwarded, and only after the caller
 * has already decided the session is gated.
 *
 * pointer_move is throttled so the log is "pointer was active", not a path.
 */

function startInputHook(uIOhook, {
  onKeydown,
  onClick,
  onPointerMove,
  pointerMoveMinIntervalMs = 500
} = {}) {
  if (!uIOhook || typeof uIOhook.on !== 'function') {
    throw new Error('uIOhook instance is required');
  }

  if (onKeydown) {
    uIOhook.on('keydown', () => {
      onKeydown(Date.now());
    });
  }

  if (onClick) {
    uIOhook.on('mousedown', () => {
      onClick(Date.now());
    });
  }

  if (onPointerMove) {
    let lastSent = 0;
    uIOhook.on('mousemove', () => {
      const now = Date.now();
      if (now - lastSent < pointerMoveMinIntervalMs) return;
      lastSent = now;
      onPointerMove(now);
    });
  }

  uIOhook.start();

  return () => {
    try {
      uIOhook.stop();
    } catch {
      // ignore
    }
  };
}

module.exports = { startInputHook };
