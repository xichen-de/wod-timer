# Workouts as JSON

**Restore presets** in the menu on the home screen imports workouts from a JSON file. To have an AI assistant write one, give it this page together with your workout.

```json
{
  "format": "wod-timer-presets",
  "version": 1,
  "presets": [
    {
      "name": "Kettlebell day",
      "mode": "MIX",
      "rounds": 1,
      "preStartSeconds": 10,
      "mixBlocks": "AMRAP:300000,REST:30000,EVERY:150000:4,REST:90000,EVERY:60000:8",
      "notes": [
        "Warm-up: march, shoulder circles, squats",
        "Set out 16 kg and 12 kg",
        "Deadlift 10\nFloor press 8",
        "Water",
        ["Swing 12", "March 20 s per side"]
      ]
    }
  ]
}
```

`mixBlocks` lists up to 20 blocks, separated by commas without spaces. All times are in milliseconds:

| Block | Meaning |
| --- | --- |
| `AMRAP:duration` | As many rounds as possible |
| `EVERY:interval:rounds` | EMOM, or any other interval length |
| `INTERVALS:work:rest:rounds` | Work and rest intervals |
| `FOR_TIME` or `FOR_TIME:cap` | For Time, without or with a time cap |
| `REST:duration` | Rest between blocks |

`rounds` repeats the whole sequence. `notes` is optional and says what to do:

- It needs exactly one entry per block, in the same order. Use `""` for a block without a note.
- Put each exercise on its own line with `\n`, and keep lines short so they can be read from a distance. A note can have up to 200 characters, but the running timer shows at most four lines, which is about 140 Latin or 70 Chinese characters.
- In `EVERY` and `INTERVALS` blocks, a list of up to 10 texts takes turns round by round. The example swings in odd rounds and marches in even rounds.

A preset can also be a single mode: use `FOR_TIME`, `AMRAP`, `EVERY_X_MINUTES` or `INTERVALS` as `mode`, with `durationMillis`, `intervalMillis`, `workMillis`, `restMillis` and `rounds` as needed, and one entry in `notes`. A For Time cap also needs `"forTimeCapEnabled": true`.
