"""用 Python 标准库重新生成四种单击音效，原始素材均为合成波形。"""

import math
import struct
import wave
from pathlib import Path


RATE = 44_100
OUTPUT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"


def strike(t, modes):
    # 每个振动模式的参数依次为频率 (Hz)、相对强度和衰减时间常数 (s)。
    return sum(level * math.exp(-t / decay) * math.sin(math.tau * hz * t)
               for hz, level, decay in modes)


def glass(t):
    return strike(t, ((1320, 1, .083), (2778, .22, .042), (4325, .08, .014)))


def bell(t):
    # 两个接近的共振峰让铜铃尾音自然起伏。
    return strike(t, ((830, 1, .112), (836, .28, .10), (1715, .37, .078),
                      (2310, .22, .052), (3643, .11, .029)))


def drop(t):
    # 气泡缩小时频率迅速上升，积分得到连续的相位。
    phase = math.tau * (1270 * t - 760 * .027 * (1 - math.exp(-t / .027)))
    return (math.sin(phase) * math.exp(-t / .047)
            + .13 * math.sin(2 * phase) * math.exp(-t / .018))


def wood(t):
    return strike(t, ((618, 1, .038), (1534, .44, .016), (2574, .28, .007),
                      (3862, .11, .003)))


def render(voice, duration, target_rms):
    count = round(RATE * duration)
    samples = []
    for i in range(count):
        # 平滑起音和末端，避免播放器在边界产生突变声。
        edge = min(1, i / (.0015 * RATE), (count - 1 - i) / (.020 * RATE))
        samples.append(voice(i / RATE) * (.5 - .5 * math.cos(math.pi * edge)))

    # 按前 100 ms 校准响度，给短促、偏低的音色略多余量。
    onset = samples[:RATE // 10]
    rms = math.sqrt(sum(s * s for s in onset) / len(onset))
    peak = max(map(abs, samples))
    gain = min(target_rms / rms, .85 / peak)
    pcm = (round(s * gain * 32767) for s in samples)
    path = OUTPUT / f"save_{voice.__name__}.wav"
    with wave.open(str(path), "wb") as wav:
        wav.setparams((1, 2, RATE, count, "NONE", "not compressed"))
        wav.writeframes(struct.pack(f"<{count}h", *pcm))
    print(f"{path.name}: {duration * 1000:.0f} ms, peak {20 * math.log10(peak * gain):.1f} dBFS")


if __name__ == "__main__":
    OUTPUT.mkdir(parents=True, exist_ok=True)
    render(glass, .390, .184)
    render(bell, .490, .187)
    render(drop, .250, .196)
    render(wood, .200, .217)
