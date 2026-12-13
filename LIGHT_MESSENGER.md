# Light Messenger v0.1
The original Flash Speed Tester is retained in :app. The new :messenger has a separate application ID, so both can be installed.

## Hardware
Arduino Uno: 5V -> LDR -> A0 -> 10k resistor -> GND. No transmitter LED or LCD needed. Use Arduino Serial Monitor at 115200 baud. Shield rapid flashes from eyes.

## First test
Upload Arduino/Light_Messenger_Receiver/Light_Messenger_Receiver.ino, wait for READY, aim the phone torch at the sensor, select Safe (50ms), and send A. Then test HELLO and HELLO WORLD. Try Normal (30ms) only after success. Fast (20ms) is experimental. The phone reports transmission, not receipt; CRC OK is printed on the Arduino.

## Protocol
OFF 500ms, ON 500ms, OFF 500ms; rate marker ON 100/200/300ms for 20/30/50ms bits respectively; OFF 400ms. Then frames: 55 AA 00 FF A5 LEN PAYLOAD CRC. Each frame is start 1, eight LSB-first bits, two low stop bits. CRC-8 poly 07 init 00 no reflection xorout 00, covering LEN followed by payload. Receiver uses 75% reference threshold for start-edge detection, learns a separate data threshold from training, samples at 50% after detected edge, checks second stop bit and CRC. Printable ASCII 1-20 bytes. Android schedules within each frame using monotonic clock; excessive transition lateness aborts. This is an experimental first integration, not hardware-validated.
