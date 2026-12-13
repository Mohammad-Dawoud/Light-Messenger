# Optical protocol
## Physical layer
OOK, idle OFF, light ON = 1. Printable ASCII (0x20–0x7E), 1–32 bytes in v0.3. Older v0.1/v0.2 receivers accept 1–20 only.

## Packet
| Field | Value |
|---|---|
| Reference | OFF 500 ms, ON 500 ms, OFF 500 ms |
| Rate marker | ON 100/200/300 ms for Fast/Normal/Safe |
| Guard | OFF 400 ms |
| Training | 55 AA 00 FF (hex) |
| Sync | A5 (hex) |
| Length | One byte, 1–32 |
| Payload | Printable ASCII |
| Integrity | CRC-8 over length and payload |

Each byte after the guard has one ON start bit, eight data bits LSB-first, and two OFF stop bits. The receiver re-synchronizes at the rising start edge for every byte. CRC parameters: polynomial 0x07, initial 0x00, no reflection, XOR-out 0x00.

## Timing
| Mode | Bit interval | Raw bit rate | Ideal 32-character packet |
|---|---:|---:|---:|
| Safe | 50 ms | 20 bps | 23.65 s |
| Normal | 30 ms | 33.3 bps | 14.97 s |
| Fast | 20 ms | 50 bps | 10.58 s |

Duration = 1900 ms + rate-marker duration + (payload length + 7) × 11 × bit interval. Actual timings may differ. These are raw bit rates, not useful payload throughput.

## Receiver
A0 measures a 5V/LDR/10kΩ divider. Reference contrast must be at least 100 ADC units; the initial edge threshold is 75% of reference contrast above ambient. Four known training frames determine a separate data threshold from the midpoint of the highest zero and lowest one samples; minimum gap 12. Samples are taken halfway through each bit relative to the detected start edge. The second stop bit, sync byte, length, printable range and CRC are checked.

LCD updates occur during the long reference guard or outside the timed data acquisition. On success, v0.3 maps characters 1–16 to row 1 and 17–32 to row 2, preserving spaces. On failure the previous valid message is retained and restored after a temporary error.

## Safety and scope
Shield rapid flashes from eyes. CRC is not a security mechanism. The phone reports transmission completion only, not delivery. The modulation and timing logic are unchanged from the earlier version; v0.3 extends the length and changes display formatting.
