"""Speaks one video's narration, a file per row of its table in tutorial_scripts.md.
usage: narrate.py <tutorial_scripts.md> <video number> <output folder> [voice] [speed]
Writes line<N>.wav and durations.txt, which the recording reads (record.mjs).
PHONEMES=1 prints what the voice will say in place of speaking it."""
import os, re, sys
HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = os.environ.get("KOKORO_MODEL", os.path.join(HERE, "model"))
# The series' voice: "female-nova" among the samples, Kokoro's af_nova a little under its own pace.
VOICE, SPEED = "af_nova", 0.95
# What the model misreads, in its own phonemes (print them with PHONEMES=1), and what to say instead.
SAID = {
}
# Words written for the eye, respelled for the voice before it is phonemized.
RESPELL = {
    ".elicit": " dot elicit",
    "FIELD_EXIST": "field exist",
    "GREATER THAN": "greater than",
    "EQUAL": "equal",
    "Yes No": "Yes, No",
    "id": "I D",
    "ID": "I D",
}

def rows(script, number):
    text = open(script, encoding="utf-8").read()
    section = re.search(rf"\n## {number}\. .*?(?=\n## \d+\. |\Z)", text, re.S).group(0)
    lines = []
    for line in section.split("\n"):
        if line.startswith("|") and not line.startswith("|---") and "| Narration |" not in line:
            lines.append(line.strip().strip("|").split("|")[-1].strip().replace("`", ""))
    return lines

if __name__ == "__main__":
    script, number, out = sys.argv[1], sys.argv[2], sys.argv[3]
    voice = sys.argv[4] if len(sys.argv) > 4 else VOICE
    speed = float(sys.argv[5]) if len(sys.argv) > 5 else SPEED
    lines = rows(script, int(number))
    if os.environ.get("WORDS"):
        print(f"video {number}: {sum(len(line.split()) for line in lines)} words in {len(lines)} lines")
        sys.exit(0)
    import soundfile as sf
    from kokoro_onnx import Kokoro
    k = Kokoro(os.path.join(MODEL, "kokoro-v1.0.onnx"), os.path.join(MODEL, "voices-v1.0.bin"))
    os.makedirs(out, exist_ok=True)
    lengths = []
    for i, line in enumerate(lines):
        for seen, spoken in RESPELL.items():
            line = re.sub(rf"(?<![A-Za-z]){re.escape(seen)}(?![A-Za-z])", spoken, line)
        phonemes = k.tokenizer.phonemize(line, "en-us")
        for wrong, right in SAID.items():
            phonemes = phonemes.replace(wrong, right)
        if os.environ.get("PHONEMES"):
            print(i + 1, line, "\n   ", phonemes)
            continue
        samples, rate = k.create(phonemes, voice=voice, speed=speed, is_phonemes=True)
        sf.write(os.path.join(out, f"line{i + 1}.wav"), samples, rate, subtype="PCM_16")
        lengths.append(len(samples) / rate)
    if lengths:
        open(os.path.join(out, "durations.txt"), "w").write("".join(f"{x:.3f}\n" for x in lengths))
        print(f"video {number}: {len(lengths)} lines, {sum(lengths):.1f} s spoken")
