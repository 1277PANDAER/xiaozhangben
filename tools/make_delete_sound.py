"""生成原创、无旋律的短促气流删除音。只用确定性噪声和扫频滤波。"""
import math
import random
import struct
import wave
from pathlib import Path

RATE = 48000
DURATION = 0.26

def render():
    rng = random.Random(130)
    count = round(RATE * DURATION)
    low = previous_low = high = 0.0
    samples = []
    for i in range(count):
        u = i / (count - 1)
        # 宽带气流由亮到暗滑走，无固定音高。两端归零避免爆音。
        cutoff = 700 + 6500 * (1 - u) ** 1.7
        alpha = 1 - math.exp(-math.tau * cutoff / RATE)
        low += alpha * (rng.uniform(-1, 1) - low)
        high = math.exp(-math.tau * 450 / RATE) * (high + low - previous_low)
        previous_low = low
        envelope = math.sin(math.pi * u) ** 1.25 * math.exp(-2.5 * u)
        samples.append(high * envelope)
    gain = 0.62 / max(abs(x) for x in samples)
    output = Path(__file__).resolve().parents[1] / "app/src/main/res/raw/delete_whoosh.wav"
    with wave.open(str(output), "wb") as audio:
        audio.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
        audio.writeframes(b"".join(struct.pack("<h", round(x * gain * 32767)) for x in samples))
    print(f"{output.name}, {DURATION:.2f} s, mono PCM16 {RATE} Hz")

if __name__ == "__main__":
    render()
