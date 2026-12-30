package com.whitefood.moderncod.callingcard;

/** Stable diagnostics for image validation, file access and uploads. No game dependencies. */
public enum CallingCardError {
   EMPTY,
   TOO_LARGE,
   INVALID_FORMAT,
   DIMENSIONS_EXCEEDED,
   READ_FAILED,
   DECODE_FAILED,
   SAVE_FAILED,
   DISABLED
}
