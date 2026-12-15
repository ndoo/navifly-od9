---
description: "Checking whether the car's speakers are wired in phase with the Navifly OD9's built-in microphone in the DSP sound app, and what to do about the result."
---

# Speaker phase check

This page is for drivers who use the [DSP sound app](index.md) and want to know whether their speakers are wired in phase. A speaker wired with its two leads swapped cancels bass and blurs the stereo image. The `Phase` button on the app's Calibration page checks the left speakers against the right ones with the unit's built-in microphone, and either corrects the result in software or tells you which speaker to rewire. The check was run in a car with front speakers only. **[OD9]**

![Calibration page of the DSP app with the Phase button beside Measure cabin](img/phase-button.png)

## Running a check

The check needs DSP installed through its package, which brings the effect library, and a quiet cabin.

1. Close the doors and set a normal listening volume.
2. Tap `Phase`, then `Start`. Low tones play for about ten seconds; keep the cabin quiet.
3. Read the result screen. Your sound settings come back when the check ends.

Run the check before a [cabin calibration](calibration.md), because a correction changes the cabin response.

```mermaid
flowchart TB
    A["<b>Tap Phase</b><br/>hold if there's a saved correction"] --> B["<b>Check Speaker Phase</b><br/>close doors, normal volume, Start"]
    B --> C["<b>Checking Speaker Phase</b><br/>low tones play, about 10 s"]
    C --> D{"Result"}
    D -->|in phase| E["<b>Speakers in Phase</b><br/>nothing to do"]
    D -->|left and right disagree| F["<b>Phase Corrected</b><br/>DSP inverts one channel"]
    D -->|"left and right disagree,<br/>library without polarity switch"| G["<b>Left and Right Out of Phase</b><br/>update the system"]
    D -->|one side disagrees| H["<b>Rewire Speakers</b><br/>swap the wires of the speaker marked red"]
    D -->|nothing clear| I["<b>Phase Check Stopped</b><br/>raise the volume, keep quiet"]
    H --> J["<b>Check again</b>"]
    I --> J
    J --> C
```

Once a correction is saved, a tap on `Phase` switches it on or off and holding the button runs a new check; otherwise a tap shows the last result, with `Check again`. The button turns red when the result needs your attention.

![The Phase button: not checked, checked, correction on, correction off, needs attention](img/phase-states.png)

| | |
|---|---|
| ![Check Speaker Phase, first screen](img/phase-ready.png) | ![Checking Speaker Phase, front pair playing](img/phase-running.png) |
| Before the check | While the tones play |

## Results

| Result | What to do |
|---|---|
| Speakers in Phase | Nothing. |
| Phase Corrected | Leave the correction on. If you have a cabin correction, measure the cabin again. |
| Left and Right Out of Phase | The effect library in the system image has no polarity switch, which arrived with library version 5 ([DSP app internals](internals.md#library-versions)). Install a package built from `recipes/dsp/`, or swap the wires of the speakers on one side. |
| Rewire Speakers | Swap the two wires of the speaker marked red, then tap `Check again`. |
| Phase Check Stopped | Raise the volume, keep the cabin quiet and tap `Check again`. |

| | |
|---|---|
| ![Speakers in Phase: front pair in phase, rear pair not connected](img/phase-in-phase.png) | ![Left and Right Out of Phase: Update the system to correct this](img/phase-unsupported.png) |
| Speakers in Phase | Left and Right Out of Phase, library without polarity switch |
| ![Rewire Speakers: rear right marked Swap wires in red](img/phase-rewire.png) | ![Phase Check Stopped: Raise the volume and check again](img/phase-stopped.png) |
| Rewire Speakers | Phase Check Stopped |

## Limits

The app's code sets these limits **[src]**:

- Only left against right is checked.
- Speakers that are not connected are shown as such and left out.
- With `Subwoofer output` on, the check advises rewiring in place of the correction when the subwoofer is fed from left plus right, because the correction would cancel its bass ([Subwoofer feed and left/right phase](../../hardware/audio.md#subwoofer-feed-and-leftright-phase)). The correction is off while `Subwoofer output` is on, unless the check found no subwoofer.

## Not tested

- Comparing front against rear speakers and the subwoofer: they may be too far apart at the microphone to compare. **[?]**
- A car with rear speakers or a subwoofer connected. **[?]**

## How it works

The check plays a low sweep through each speaker pair with both channels alike and then with one inverted, and compares the levels at the microphone. [Speaker phase check](internals.md#speaker-phase-check) in the internals has the details.
