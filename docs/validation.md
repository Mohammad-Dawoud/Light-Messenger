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

## v0.3 hardware result (13 December 2026)
A 32-character message was successfully transferred in Normal mode (30 ms per bit). The receiver reported:

```text
Ambient ADC: 567
Bright ADC: 909
Edge threshold: 823
Data threshold: 822
Training gap: 138
Length: 32
CRC-8: 0xE2
TEXT: ABCDEFGHIJKLMNOP1234567890abcdef
CRC OK
READY
```

## Remaining regression checks
- Send a short message afterward: verify unused cells clear.
- Send a 32-character message in Safe mode; optionally compare Fast mode. Failures must never replace the last validated message with corrupted text.
- Confirm the app prevents entry of more than 32 characters and rejects non-printable/non-ASCII input.
- Confirm cancellation extinguishes the flashlight; transmission completion is not presented as delivery confirmation.

Hardware testing is distinct from APK compilation.
