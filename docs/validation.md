# Validation notes
## Observed earlier engineering tests
| Target bit interval | Pulses detected at 85% threshold | Observation |
|---|---:|---|
| 100 ms | 30/30 | Stable alternating pulses |
| 50 ms | 30/30 | Stable alternating pulses |
| 20 ms | 50/50 | Some dispatch delays |
| 10 ms | 49/50 | Unstable timing; not selected |

These counts concern threshold crossings, not direct optical latency or bit error rate for arbitrary messages.

The user reported successful integrated LCD operation with repeated transmissions in all three modes in v0.2, with occasional failures in Fast. A prior 20-byte message had training gaps of 223 (Safe), 133 (Normal), and 106 (successful Fast attempt). A Fast attempt returned CRC_MISMATCH before a successful retry. Exact trial counts are unavailable.

## v0.3 acceptance checks (pending physical test)
- Send `ABCDEFGHIJKLMNOP1234567890abcdef` (32 ASCII characters) in Normal mode. Expect exactly two rows of 16 characters and CRC OK.
- Send a short message afterward: verify unused cells clear.
- Send a 32-character message in Safe mode; optionally compare Fast mode. Failures must never replace the last validated message with corrupted text.
- Confirm the app prevents entry of more than 32 characters and rejects non-printable/non-ASCII input.
- Confirm cancellation extinguishes the flashlight; transmission completion is not presented as delivery confirmation.

Hardware testing is distinct from APK compilation.
