# Author's video tutorials

Seventeen short screencasts with voice-over, made from the author's manual
(`../manual/elicit-author-manual.tex`): from signing in to an exported survey. Each is under five
minutes; they run from 47 to 94 seconds.

| Path | What it is |
| --- | --- |
| `tutorial_scripts.md` | the scripts: for each video, what the screen does and what is said |
| `youtube.md` | the title and description to paste into YouTube Studio for each video |
| `tools/videos.mjs` | each video's pointer moves, clicks and keys, line by line of its script |
| `tools/recorder.mjs`, `tools/record.mjs` | drive a real Chromium against a running Author and photograph every frame |
| `tools/narrate.py` | speaks a video's narration, a sound file per line |
| `tools/assemble.py` | draws the pointer on the frames and joins them with the voice into an MP4 |
| `tools/record.sh` | does all three for every video, or for the ones named |
| `tools/snapshot.sh` | keeps and brings back Author's database between videos |
| `build/` | the videos, `NN-name.mp4`, 1920 by 1080 |
| `work/` | **not committed**: the takes (frames, sound, cues) and the database snapshots |

## How a video is made

1. `narrate.py` reads the right column of the video's table in `tutorial_scripts.md` and speaks
   each row with the series' voice, **`female-nova`**: Kokoro's `af_nova` at 0.95 of its own pace.
   It writes `line<N>.wav` and `durations.txt`.
2. `record.mjs` runs the video's function in `videos.mjs`. Every `say(n)` begins line *n* once the
   line before it has ended, so the picture waits for the voice; `until` and `rest` hold the
   picture while a line is spoken. Nothing is a still drawn by hand: each frame is a screenshot
   of the page, 1440 by 810 photographed at 4/3.
3. `assemble.py` draws the pointer and the ring a click leaves, lays each line of the voice at
   its cue, and encodes the MP4.

A row of a script and a `say` block of its function belong together: change one and change the
other. `narrate.py` and the function must agree on the number of lines, or the take fails.

## Making them

The videos are recorded on a stack of their own, so the Surveys list holds nothing but the
series' survey and your own database is left alone. From the umbrella, with the images built
(`./buildDockerImages.sh Author` after a change to Author):

```bash
SURVEY_AUTHORIZATION=OIDC docker compose -p esurvey-videos down -v      # an Author with no survey
SURVEY_AUTHORIZATION=OIDC docker compose -p esurvey-videos up -d db keycloak author-survey author
```

It uses the usual ports, so the everyday stack is stopped meanwhile. Then, once:

```bash
python3 -m venv ~/.venvs/elicit-videos                                  # Python 3.10 or later
~/.venvs/elicit-videos/bin/pip install -r Author/docs/videos/tools/requirements.txt
npm --prefix Author/docs/videos/tools install && npm --prefix Author/docs/videos/tools run browser
```

and the voice model, two files of the `kokoro-onnx` project's `model-files-v1.0` release
(`kokoro-v1.0.onnx`, `voices-v1.0.bin`), in `tools/model/` or wherever `KOKORO_MODEL` points.

```bash
export PYTHON=~/.venvs/elicit-videos/bin/python
Author/docs/videos/tools/record.sh          # all seventeen, about 25 minutes
Author/docs/videos/tools/record.sh 6 7      # only these two
```

**A video starts where the one before it ended.** Videos 2 to 8 build the survey on camera and
the later ones add to it, so a full run starts from an Author with no survey, and `record.sh`
keeps a snapshot of Author's database after each video (`work/snapshots/after-NN.dump`). Naming
videos restores the snapshot of the one before the first, which restarts Author and its preview
Survey; the videos named are then recorded in the order given, so name a run of neighbors.
Video 1 changes nothing. Video 17 signs in as the realm's `admin`.

To try a video's steps without the voice, `node tools/record.mjs <work folder> <number> --dry`
walks it and leaves a screenshot for each line in `<work folder>/<NN>/dry/`. A dry walk changes
the survey as a take does, so restore the snapshot before the real one.

## When the voice misreads a word

`PHONEMES=1 python tools/narrate.py tutorial_scripts.md <number> /tmp/x` prints what will be
said. Respell a word written for the eye in `RESPELL` (".esurvey" is said "dot e survey"), or
correct the phonemes in `SAID`.

Check every new line that holds a word spelled one way and said two: use, close, read, live,
record, progress, export. The voice picks one reading without the sentence ("Close" came out as
the opposite of far, "lives here" as in nine lives), and `SAID` holds the corrections.

A line that ends by naming the next video ("Next: users.") is spoken in two parts with a
one-second pause between them (`NEXT` and `PAUSE` in `narrate.py`).

## When a screen changes

A take that cannot find a control stops with the control's name and leaves
`work/failed-<number>.png`. Correct the step in `videos.mjs` and the row in
`tutorial_scripts.md`, then record that video and those after it that show the change.
