"""Generates the bundled fallback alarm tone (a soft two-note chime, 2 s loop)."""
import math, struct, sys, wave

RATE = 22050
def note(freq, start, dur, out):
    for i in range(int(dur * RATE)):
        t = i / RATE
        env = min(1.0, t / 0.01) * math.exp(-t * 6)
        s = env * (math.sin(2 * math.pi * freq * t) + 0.3 * math.sin(2 * math.pi * freq * 2 * t))
        j = int(start * RATE) + i
        if j < len(out):
            out[j] += s

out = [0.0] * int(2.0 * RATE)
for k, f in enumerate([880, 1175, 880, 1175]):
    note(f, k * 0.18, 0.6, out)
peak = max(abs(x) for x in out)
with wave.open(sys.argv[1], "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
    w.writeframes(b"".join(struct.pack("<h", int(x / peak * 0.8 * 32767)) for x in out))
