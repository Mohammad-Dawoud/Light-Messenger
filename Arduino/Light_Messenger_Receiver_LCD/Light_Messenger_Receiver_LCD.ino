// Light Messenger v0.2 - Arduino Uno / LDR / LCD 16x2 I2C.
// A0 rises when illuminated. LCD: 5V, GND, SDA A4, SCL A5.
// Install hd44780 by Bill Perry from Arduino Library Manager.
#include <Wire.h>
#include <hd44780.h>
#include <hd44780ioClass/hd44780_I2Cexp.h>

hd44780_I2Cexp lcd;
bool lcdReady = false;
const uint8_t SENSOR = A0;
const uint8_t TRAIN[] = {0x55, 0xAA, 0x00, 0xFF};
const uint8_t MAX_LEN = 20;
const uint8_t SAMPLE_PHASE = 50; // relative to detected start edge
const int MIN_CONTRAST = 100;
const int MIN_TRAIN_GAP = 12;
uint32_t bitUs;
int edgeThreshold, dataThreshold;
int baseline, bright;
long idleQ8;
char message[MAX_LEN + 1];
char lastMessage[MAX_LEN + 1] = "";
bool errorVisible = false;
uint32_t errorUntil = 0;

// Pad each row to erase old characters without clearing/flickering.
void lcdRow(uint8_t row, const char *text) {
  if (!lcdReady) return;
  lcd.setCursor(0, row);
  bool ended = false;
  for (uint8_t i = 0; i < 16; i++) {
    if (!ended && *text == '\0') ended = true;
    lcd.write((uint8_t)(ended ? ' ' : *text++));
  }
}

void lcdStatus(const char *top, const char *bottom) {
  lcdRow(0, top);
  lcdRow(1, bottom);
}

// Wrap at a space when possible, otherwise at exactly 16 characters.
void showLastMessage() {
  if (!lcdReady) return;
  uint8_t len = strlen(lastMessage);
  if (!len) {
    lcdStatus("Light Messenger", "Waiting...");
    return;
  }
  char top[17] = "";
  uint8_t cut = len <= 16 ? len : 16;
  uint8_t next = cut;
  if (len > 16) {
    for (int8_t i = 16; i > 0; i--) {
      if (lastMessage[i] == ' ' && len - i - 1 <= 16) {
        cut = i;
        next = i + 1;
        break;
      }
    }
  }
  memcpy(top, lastMessage, cut);
  top[cut] = '\0';
  lcdStatus(top, lastMessage + next);
}

bool before(uint32_t deadline) {
  return (int32_t)(micros() - deadline) < 0;
}

void waitUntil(uint32_t deadline) {
  while (before(deadline)) {}
}

int averageN(uint8_t n) {
  uint32_t sum = 0;
  for (uint8_t i = 0; i < n; i++) {
    sum += analogRead(SENSOR);
    delay(2);
  }
  return sum / n;
}

// Wait for an ADC level. Timeouts use a wrap-safe clock.
bool waitLevel(bool high, int threshold, uint32_t timeout, uint32_t &when) {
  uint32_t deadline = micros() + timeout;
  while (before(deadline)) {
    int value = analogRead(SENSOR);
    if ((high && value >= threshold) || (!high && value < threshold)) {
      when = micros();
      return true;
    }
  }
  return false;
}

// Re-synchronize at every rising start bit, using a separate edge threshold.
// Collect data and stop samples without printing inside the timed region.
bool readFrame(int samples[11]) {
  uint32_t ignored, start;
  if (!waitLevel(false, edgeThreshold, 1200000UL, ignored)) return false;
  if (!waitLevel(true, edgeThreshold, 1200000UL, start)) return false;
  for (uint8_t i = 0; i < 11; i++) {
    waitUntil(start + (uint32_t)i * bitUs + bitUs * SAMPLE_PHASE / 100);
    samples[i] = analogRead(SENSOR);
  }
  return true;
}

bool expectedBit(uint8_t b, uint8_t i) {
  if (i == 0) return true;
  if (i >= 9) return false;
  return ((b >> (i - 1)) & 1) != 0;
}

uint8_t crcByte(uint8_t crc, uint8_t value) {
  crc ^= value;
  for (uint8_t i = 0; i < 8; i++)
    crc = (crc & 0x80) ? (uint8_t)((crc << 1) ^ 0x07) : (uint8_t)(crc << 1);
  return crc;
}

bool decodeFrame(uint8_t &value) {
  int samples[11];
  if (!readFrame(samples)) return false;
  // Second stop bit must be low. The first may still be decaying.
  if (samples[0] < dataThreshold || samples[10] >= dataThreshold) return false;
  value = 0;
  for (uint8_t i = 0; i < 8; i++)
    if (samples[i + 1] >= dataThreshold) value |= (uint8_t)(1U << i);
  return true;
}

const __FlashStringHelper *receivePacket(uint32_t markerStart) {
  // Initial low-to-high detection occurred before the signal settled.
  delay(280);
  bright = averageN(24);
  if (bright - baseline < MIN_CONTRAST) return F("LOW_CONTRAST");
  edgeThreshold = baseline + (bright - baseline) * 75 / 100;
  uint32_t markerEnd;
  if (!waitLevel(false, edgeThreshold, 850000UL, markerEnd)) return F("MARKER_TIMEOUT");
  uint32_t markerWidth = markerEnd - markerStart;
  if (markerWidth < 350000UL || markerWidth > 800000UL) return F("INVALID_MARKER");

  // Only update LCD during the long OFF guard after a valid reference.
  // No I2C display operations while receiving framed data.
  errorVisible = false;
  lcdStatus("Receiving...", "Please wait");

  // Fixed-width rate marker: 100ms FAST, 200ms NORMAL, 300ms SAFE.
  uint32_t rateStart, rateEnd;
  if (!waitLevel(true, edgeThreshold, 1100000UL, rateStart)) return F("RATE_START_TIMEOUT");
  if (!waitLevel(false, edgeThreshold, 500000UL, rateEnd)) return F("RATE_END_TIMEOUT");
  uint32_t width = rateEnd - rateStart;
  if (width >= 50000UL && width < 150000UL) bitUs = 20000UL;
  else if (width < 250000UL && width >= 150000UL) bitUs = 30000UL;
  else if (width >= 250000UL && width <= 400000UL) bitUs = 50000UL;
  else return F("INVALID_RATE");

  // Four known frames. Sample data, start, and second stop; ignore first stop
  // because a long ON run can make the first stop transient unreliable.
  int hiZero = -1, loOne = 1024;
  int samples[11];
  for (uint8_t f = 0; f < sizeof(TRAIN); f++) {
    if (!readFrame(samples)) return F("TRAIN_TIMEOUT");
    for (uint8_t i = 0; i < 11; i++) {
      if (i == 9) continue;
      if (expectedBit(TRAIN[f], i)) loOne = min(loOne, samples[i]);
      else hiZero = max(hiZero, samples[i]);
    }
  }
  int gap = loOne - hiZero;
  dataThreshold = (loOne + hiZero + 1) / 2;
  if (gap < MIN_TRAIN_GAP) {
    // No printing until a packet has ended or has been rejected.
    Serial.print(F("Training gap: ")); Serial.println(gap);
    return F("TRAIN_GAP_TOO_SMALL");
  }

  uint8_t sync, len, receivedCRC;
  if (!decodeFrame(sync)) return F("SYNC_FRAME_ERROR");
  if (sync != 0xA5) {
    Serial.print(F("Sync received: 0x")); Serial.println(sync, HEX);
    return F("SYNC_MISMATCH");
  }
  if (!decodeFrame(len)) return F("LENGTH_FRAME_ERROR");
  if (len < 1 || len > MAX_LEN) return F("INVALID_LENGTH");
  uint8_t crc = crcByte(0, len);
  for (uint8_t i = 0; i < len; i++) {
    uint8_t b;
    if (!decodeFrame(b)) return F("PAYLOAD_FRAME_ERROR");
    if (b < 32 || b > 126) return F("INVALID_ASCII");
    message[i] = (char)b;
    crc = crcByte(crc, b);
  }
  message[len] = '\0';
  if (!decodeFrame(receivedCRC)) return F("CRC_FRAME_ERROR");
  if (crc != receivedCRC) {
    Serial.print(F("CRC expected/received: ")); Serial.print(crc, HEX);
    Serial.print('/'); Serial.println(receivedCRC, HEX);
    return F("CRC_MISMATCH");
  }

  Serial.println(F("===== MESSAGE RECEIVED ====="));
  Serial.print(F("Bit duration (ms): ")); Serial.println(bitUs / 1000);
  Serial.print(F("Ambient ADC: ")); Serial.println(baseline);
  Serial.print(F("Bright ADC: ")); Serial.println(bright);
  Serial.print(F("Edge threshold: ")); Serial.println(edgeThreshold);
  Serial.print(F("Data threshold: ")); Serial.println(dataThreshold);
  Serial.print(F("Training gap: ")); Serial.println(gap);
  Serial.print(F("Length: ")); Serial.println(len);
  Serial.print(F("CRC-8: 0x")); Serial.println(crc, HEX);
  Serial.print(F("TEXT: ")); Serial.println(message);
  Serial.println(F("CRC OK"));
  return NULL;
}

void setup() {
  Serial.begin(115200);
  pinMode(SENSOR, INPUT);
  int lcdInit = lcd.begin(16, 2);
  if (lcdInit == 0) {
    lcdReady = true;
    lcd.backlight();
    showLastMessage();
    Serial.println(F("LCD READY"));
  } else {
    Serial.print(F("LCD ERROR: ")); Serial.println(lcdInit);
    Serial.println(F("Continuing with Serial Monitor"));
  }
  delay(500);
  idleQ8 = (long)averageN(50) << 8;
  Serial.println(F("Light Messenger v0.2 - READY"));
  Serial.println(F("Keep flashlight OFF until sending."));
}

void loop() {
  int v = analogRead(SENSOR);
  int idle = idleQ8 >> 8;
  if (v >= idle + 80) {
    baseline = idle;
    uint32_t markerStart = micros();
    const __FlashStringHelper *err = receivePacket(markerStart);
    if (err) {
      Serial.print(F("RX ERROR: ")); Serial.println(err);
      lcdStatus("Receive error!", "Please resend");
      errorVisible = true;
      errorUntil = millis() + 2000UL;
    } else {
      // Preserve only CRC-validated messages; never display a partial packet.
      memcpy(lastMessage, message, sizeof(lastMessage));
      errorVisible = false;
      showLastMessage();
    }
    // Wait for a quiet low period; do not start in the middle of a rejected packet.
    uint32_t quietSince = micros(), stop = micros() + 22000000UL;
    int quietLimit = baseline + 45;
    while (before(stop)) {
      if (analogRead(SENSOR) > quietLimit) quietSince = micros();
      if (micros() - quietSince >= 650000UL) break;
      delay(2);
    }
    idleQ8 = (long)averageN(32) << 8;
    Serial.println(F("READY"));
  } else {
    idleQ8 += (((long)v << 8) - idleQ8) / 128;
    if (errorVisible && (int32_t)(millis() - errorUntil) >= 0) {
      errorVisible = false;
      showLastMessage();
    }
    delay(2);
  }
}
