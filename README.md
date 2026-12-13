# Light Messenger
<img src="docs/logo.svg" alt="Light Messenger logo" width="96" />

**Text communication through visible light · Android + Arduino**

An educational visible-light communication prototype developed for a school technology exhibition. Send a short ASCII message using an Android phone's flashlight; an Arduino Uno decodes the optical signal with an LDR and displays CRC-validated text on a 16×2 LCD.

![System architecture](docs/architecture.svg)

## Features
- 1–32 printable ASCII characters (v0.3); exact 16-character LCD rows.
- Modern Arabic Android interface with a centered English title, three speed selectors, a project information page, an exhibition student guide, optional binary preview, estimated transmission time, default message, Arabic error messages, cancellation and progress.
- Three speeds: Safe (20 bps), Normal (33.3 bps), Fast (50 bps).
- Automatic light calibration, per-byte synchronization and CRC-8 error detection.
- Standalone receiver after programming; no Wi-Fi, Bluetooth or internet required for transmission.
- Separate Android flashlight tester retained for engineering experiments.

## Hardware
| Part | Quantity |
|---|---:|
| Arduino Uno R3 | 1 |
| LDR photoresistor | 1 |
| 10 kΩ resistor | 1 |
| LCD 1602 with I2C backpack | 1 |
| Breadboard and jumper wires | 1 set |
| Android phone with controllable rear flashlight | 1 |

Wire the LDR between 5V and A0 and the 10 kΩ resistor between A0 and GND. Connect the LCD VCC to 5V, GND to GND, SDA to A4 and SCL to A5. Disconnect power before rewiring. Shield the flashing light from people's eyes.

## Quick start
1. In Arduino IDE, install **hd44780 by Bill Perry** using Library Manager.
2. Upload [the v0.3 receiver](Arduino/Light_Messenger_Receiver_v03/Light_Messenger_Receiver_v03.ino) to the Uno. Use Serial Monitor at 115200 baud for diagnostics.
3. Download the Android APK from [Releases](../../releases/latest). Alternatively, open [GitHub Actions](../../actions), choose a successful **Build optical communication APKs** run and extract the **Light-Messenger-APK** artifact.
4. Point the phone flashlight toward the LDR while keeping the light shielded from eyes. Leave the flashlight off until transmission starts.
5. Enter a printable ASCII message and select Normal or Safe mode. Check the receiver LCD and CRC result. A completed transmission on the phone does not prove successful reception.

**Use Android v0.3 or newer with the v0.3 Arduino receiver for messages over 20 characters.** Android v0.6 improves the interface and error handling while preserving compatibility with the v0.3 receiver. Leaving the message field empty sends `Hello World!`.

## Repository layout
| Path | Purpose |
|---|---|
| [messenger/](messenger/) | Main Android application |
| [Arduino/Light_Messenger_Receiver_v03/](Arduino/Light_Messenger_Receiver_v03/) | Current 32-character LCD receiver |
| [app/](app/) | Original flashlight timing tester |
| [Arduino/Light_Messenger_Receiver/](Arduino/Light_Messenger_Receiver/) | Historical v0.1 serial receiver |
| [Arduino/Light_Messenger_Receiver_LCD/](Arduino/Light_Messenger_Receiver_LCD/) | Historical v0.2 LCD receiver |
| [docs/](docs/) | Architecture and validation notes |
| [LIGHT_MESSENGER.md](LIGHT_MESSENGER.md) | Protocol specification |
| [.github/workflows/](.github/workflows/) | Android APK build automation |

## Engineering results
Earlier alternating-pulse tests on a Samsung Galaxy S10 detected 30/30 pulses at 100 ms and 50 ms, and 50/50 at 20 ms with an appropriate threshold. The 10 ms mode showed substantial timing variation and was not adopted. The v0.2 integrated system successfully transferred 20-character messages in all three modes, with occasional CRC failures in Fast mode. These observations are not a statistical reliability guarantee. The v0.3 upgrade successfully transferred the 32-character message `ABCDEFGHIJKLMNOP1234567890abcdef` at 30 ms per bit, with training gap 138 and CRC-8 `0xE2` (CRC OK). The v0.6 interface does not change the optical protocol.

## Limitations
Printable ASCII only. Optical alignment and ambient light influence the signal. Android flashlight command latency varies between devices. CRC-8 detects many transmission errors but is not error correction or encryption. There is no return channel. Fast mode is experimental.

See [protocol details](LIGHT_MESSENGER.md) and [validation notes](docs/validation.md).

## License
[MIT](LICENSE) · Made By M.S.D 🇵🇸
