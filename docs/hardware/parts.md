---
description: "Parts on the mainboard of a Navifly OD9 head unit for repair and upgrades: markings, packages, sizes and replacements for the amplifier, supply capacitor, buck converter, inductors, chips and connectors."
---

# Parts for repair and upgrades

This page is for developers who repair or upgrade the board and need part numbers, packages and sizes to order by. The tables list what is on the board, and the sections after them cover the parts with an upgrade or a choice of replacements: the [amplifier](#amplifier), the [supply capacitor](#supply-capacitor), the [buck converter](#buck-converter) and the [inductors](#inductors).

The parts were read from photos of one OD9 board ([credits](../related-projects.md#hardware)) with these labels: **[OD9]**

- `JAC_8229C2_VER_0.6` and `2023_03_21`, printed on the board
- `ASP_AHD_MIPI`, on a sticker

Compare the labels and each marking with your own board before ordering, because other revisions may carry other parts. Sizes tagged **[?]** are scaled from the photos, so measure the old part first. The replacements are chosen from datasheets, and [the end of the page](#help-complete-this-page) lists what is still to be tested, measured or read.

## Power and audio

| Part | Marking | Package and size | Replacement |
|---|---|---|---|
| Power amplifier | `YD7388S` **[OD9]** | HZIP25B, 25 pins in line, the outline of a vertical Flexiwatt25 | YD7388S or TDA7388; [TDA7851L](#amplifier) as an upgrade |
| Supply capacitor | `LFMZ`, value on the hidden side **[OD9]** | radial aluminium can lying flat, about 12.5 × 20 mm **[?]** | [Panasonic EEU-FS1E222](#supply-capacitor) |
| Input choke | none | toroid wound with copper wire, in a black sleeve, through-hole | match the inductance and wire gauge of the old one |
| Fuse | `10`, red **[OD9]** | MINI blade fuse, 10.9 mm wide, in the power connector | 10 A MINI blade fuse |
| Electrolytic capacitors, 2 | `47 16V RVT` **[OD9]** | surface-mount can | 47 µF, 16 V or more, same diameter |
| Inductor, large | `100` **[OD9]** | moulded, body about 6.6 × 6.7 mm **[?]** | [10 µH, `06xx` size](#inductors) |
| Inductor, small | `100` **[OD9]** | wound, square with cut corners, about 4 × 4 mm **[?]** | [10 µH, 4 × 4 mm](#inductors) |
| Rectifier diodes, 2 | `M4` **[OD9]** | surface-mount, body about 4 × 2.4 mm, which fits DO-214AC **[?]** | 1 A, 400 V rectifier in DO-214AC |
| Schottky diode | `SS24` **[OD9]** | as the rectifier diodes **[?]** | SS24 (2 A, 40 V) in DO-214AC |
| Buck converter | `CN3903C` **[OD9]** | ESOP8: 8-pin SO with an exposed pad | [CN3903C or CN3903](#buck-converter) |
| Sound processor | not legible | 28 leads, looks like SSOP28 with 0.635 mm pitch **[?]** | Titan Micro TM2313 in SSOP28 ([identification](audio.md#identification)) |

DO-214AC is the diode package that suppliers also list as "SMA". It is unrelated to the SMA antenna connector below.

## Logic, memory and camera

Use this table to identify the chips. The ball-grid parts need hot-air or infrared rework equipment.

| Part | Marking | Package and size |
|---|---|---|
| SoC | not legible | ball grid, the largest chip on the front |
| RAM, 4 (two on each side) | Micron `D9RVW` **[OD9]** | 78-ball grid, about 8 × 10.5 mm **[?]** |
| eMMC | not decoded | ball grid, about 11.5 × 13 mm **[?]** |
| Camera decoder | Techpoint `TP995x`, last digit not legible **[OD9]** | square package with leads on four sides |

## Connectors

The descriptions are worded as search terms for suppliers.

| Part | Description |
|---|---|
| GPS antenna socket | SMA RF connector: vertical through-hole jack for a circuit board, square base with four ground posts. Check the centre contact (SMA or RP-SMA) and the post spacing on the old part **[?]** |
| Radio antenna socket | car-radio aerial socket for a circuit board, through-hole, green insulator |
| Power and speakers ([connector A](wiring.md#connector-a-power-and-speakers)) | 16-pin (2 × 8) car-radio power header, black, through-hole, with the fuse holder in its housing |
| White headers | shrouded, keyed 2-row through-hole headers with 2.0 mm pitch **[?]**: a four-section block and a separate 2 × 10, in the layout below |

From left to right, seen from the back of the radio with the fuse on the right: **[OD9]**

```text
[ 2x5 ][ 2x3 ][ 2x2 ][ 2x4 ]   [ 2x10 ]   [ power and speakers 2x8, fuse above ]
```

## Disconnecting the flat cables

Flat flexible cables (FFCs) join the board to the rest of the unit, five of them on the photographed OD9. **[OD9]** They look alike, and a cable can also be pushed into its ZIF socket upside down, so mark them before you pull the first one:

1. Number the cables from left to right with a marker, on the face that points up at you.
2. Take a photo of the board with every cable in place and its number visible, since the sockets are on more than one side of the board.
3. Open the latch of each socket before you pull the cable out.
4. When you refit them, match each number to the photo, with the numbered face up, and close the latch.

## Amplifier

For a repair, fit a YD7388S or the ST TDA7388, whose pinout it follows. The ST TDA7851L is the upgrade in the same outline: 28 W against 19 W, a gain of 1.7 dB. All three amplify by 26 dB, so the volume scale stays the same. **[DS]**

| **[DS]** | [YD7388S](https://datasheet.lcsc.com/datasheet/pdf/8deed6821c32a0d0092189b5817c401f.pdf?productCode=C19725855) | [TDA7388](https://www.st.com/resource/en/datasheet/tda7388.pdf) | [TDA7851L](https://www.st.com/resource/en/datasheet/tda7851l.pdf) |
|---|---|---|---|
| Output per channel at 14.4 V, 4 Ω, 10 % distortion | 19 W | 26 W | 28 W |
| Standby and mute, on / off | ≥ 3.5 V / ≤ 1.5 V | ≥ 3.5 V / ≤ 1.5 V | ≥ 2.6 V / ≤ 1.2 V |
| Pin 25 | unconnected | `HSD` | clip detect output |

Keep 4 Ω speakers and the 10 A fuse with any of them.

### Pin 25 of the TDA7851L

Pins 1–24 match the YD7388S. **[DS]** Before fitting a TDA7851L, check with a meter whether the pad of pin 25 connects to anything on the board: **[?]**

- **The pad is unconnected.** Fit the TDA7851L as it is, and [open an issue on GitHub](https://github.com/ndoo/navifly-od9/issues) with the board's labels so that this page can be updated.
- **The pad is connected, or you are unsure.** Trim pin 25 off the TDA7851L before soldering. The pin only reports clipping, so the amplifier plays without it. **[?]**

### Cooling

The amplifier sits in a slot of the die-cast aluminium back, which is filled with thermal compound. **[OD9]** Note which wall of the slot the metal tab faces when you take the board out. When you refit it, clean the slot and refill it with electrically non-conductive compound, and put back the blue thermal pad and the four board screws.

## Supply capacitor

Fit a **Panasonic EEU-FS1E222**, which serves as replacement and upgrade: it has a higher voltage rating, a lower impedance and a higher ripple current than the likely original. **[?]**

| | EEU-FS1E222 **[DS]** | Likely original **[?]** |
|---|---|---|
| Capacitance | 2200 µF | 1200–3300 µF |
| Voltage | 25 V | 16 V, close to the 14.4 V of a running car |
| Impedance | 15 mΩ | 34–42 mΩ |
| Ripple current | 3.19 A | 1.7–1.9 A |
| Diameter and length | 12.5 × 25 mm | 13 × 21 mm |
| Lead spacing | 5 mm | measure the old part |

- **Size.** Use a can of at most 30 mm length and 13 mm diameter. A 25 mm can leaves about 8 mm to the small `100` inductor and a 30 mm can about 3 mm, and the choke sits beside it. **[?]**
- **Lead form.** Order the straight-lead version; the `B` suffix is the taped version.
- **Fitting.** Match the polarity stripe to the board, and hold the can down with neutral-cure silicone against vibration, because it lies on its side.

The value of the original is printed on the side that faces the board, so read it when you remove the part. The column above is inferred from the brand and the size: `LFMZ` is a brand of [Dongguan Haoyi Electronic Technology](http://www.haoyidg.com/index.asp) (`东莞市浩懿电子科技`), whose [TE series table](http://www.haoyidg.com/images/UploadFile/2014-3/18/te3.jpg) has 1200 and 1500 µF at 16 V in this size, and sellers list 3300 µF at 16 V in the same can. The impedance and ripple figures are those of the TE series. **[?]**

## Buck converter

Fit a `CN3903C` or a [CN3903](http://www.dcx-ic.com/public/static/uploads/file/20231010/20231010110029_3509.pdf). Both are step-down converters by Chipnet (`芯维尔`) in the same package, and they differ only in the absolute maximum input among the values compared, so the `C` looks like a voltage grade of the same chip. **[?]** The `CN3903C` values here and below are from an article based on its datasheet V0.4 ([credits](../related-projects.md#hardware)).

| | CN3903C **[?]** | CN3903 **[DS]** |
|---|---|---|
| Input | 4.5–36 V | 4.5–36 V |
| Absolute maximum input | 45 V | 50 V |
| Output current | 3 A | 3 A |
| Feedback voltage | 0.925 V (0.910–0.940 V) | 0.925 V (0.910–0.940 V) |
| Switching frequency | 500 kHz | 500 kHz |
| Switch resistance, high / low side | 120 / 80 mΩ | 120 / 80 mΩ |
| Compensation | internal | internal |

### Pinout

The numbers are those of the CN3903. **[DS]** Before fitting one in place of a `CN3903C`, compare them with the traces on the board. **[?]**

| Pin | Function |
|---|---|
| 1 | bootstrap |
| 2 | input |
| 3 | switch |
| 4 | ground |
| 5 | feedback |
| 6 | unconnected |
| 7 | enable |
| 8 | unconnected |
| Pad | ground |

### Fault-finding

Use these `CN3903C` values to check the converter and the parts around it. **[?]**

| Item | Value |
|---|---|
| Enable, pin 7 | on above 1.5 V, off below 0.4 V |
| Input at which it shuts down | below 3.9 V and above 38 V |
| Input capacitors | 10 µF ceramic rated 50 V or more, and 0.1 µF |
| Output capacitor | 22 µF ceramic |
| Bootstrap capacitor, pin 1 to pin 3 | 0.1–1 µF, 10 V or more |
| Inductor for 3.3 V or 5 V output | 2.2–10 µH, saturation current 4 A or more |

The two resistors at pin 5 set the output voltage: 0.925 V × (upper + lower) ÷ lower. Read them to find the voltage to expect. The usual pairs are: **[?]**

| Output | Upper | Lower |
|---|---|---|
| 3.3 V | 26.1 kΩ | 10 kΩ |
| 5 V | 50 kΩ | 11.3 kΩ |
| 12 V | 136 kΩ | 11.3 kΩ |

## Inductors

Both are marked `100`, the code for 10 µH. Measure the height of the old part, and choose a replacement of about the same height. The saturation current in the tables is the current at which the inductance has dropped by 30 %. **[DS]**

### Large inductor

The size matches the `06xx` moulded outline, also sold as 7030: 7.0 × 6.6 mm, with a 3.0 mm wide terminal on each of two opposite sides. **[?]** The last two digits of that code give the height, so `0630` is about 3 mm tall. **[DS]** The part sits beside the buck converter, which needs an inductor with 4 A of saturation current or more, and both parts below meet that. **[?]**

| Maker and part **[DS]** | Body, height | Saturation | Resistance, max. | Voltage |
|---|---|---|---|---|
| Cjiang (`长江微电`) [FXL0630-100-M](https://datasheet.lcsc.com/datasheet/pdf/40dfb6cb4606b2ccaa4e89438a42f563.pdf?productCode=C167221) | 7.0 × 6.6 mm, 3.0 mm | 4.9 A | 68 mΩ | 30 V; 75 V as FXL0630-100-MV75 |
| Würth Elektronik [74437346100](https://www.we-online.com/components/products/datasheet/74437346100.pdf) (WE-LHMI 7030) | 7.3 × 6.6 mm, 2.8 mm | 9.8 A typical | 85 mΩ | 120 V |

Both are made for the same pads, 8.4 mm across and 3.5 mm wide. **[DS]** If the inductor turns out to run from the car's supply, choose the 75 V Cjiang version or the Würth part for their voltage margin.

### Small inductor

These parts are 4 × 4 mm and at most 1.8 mm tall. **[DS]** The old part has metal at its corners **[?]**, so compare its pads with the last column before choosing.

| Maker and part **[DS]** | Saturation | Resistance | Pads |
|---|---|---|---|
| Cjiang [FNR4018S100MT](https://datasheet.lcsc.com/datasheet/pdf/a0b12ba9dfe6b9e66b6bb852b7c71c03.pdf?productCode=C167879) | 1.3 A | 234 mΩ max. | two strips |
| Würth Elektronik [74404042100](https://www.we-online.com/components/products/datasheet/74404042100.pdf) (WE-LQS 4018) | 1.7 A typical | 150 mΩ ±20 % | two strips |
| Coilcraft [LPS4018-103](https://www.coilcraft.com/getmedia/31b05c96-4c4c-4498-8dbb-fe092de76bad/lps4018.pdf) | 1.3 A | 200 mΩ max. | two C-shaped pads around the corners |

If the old part is about 3 mm tall, the Cjiang FNR4030S100MT has that height, 1.95 A and 130 mΩ. **[DS]**

## Before switching on

1. Check the polarity of the capacitors and diodes and the pin 1 mark of the chips.
2. Check the supply input and each repaired rail for a short to ground.
3. Check the number, the side and the latch of each [flat cable](#disconnecting-the-flat-cables).
4. Refit the board in its back so that the amplifier is cooled.
5. Power it from a current-limited 12 V supply with the speakers disconnected. One OD9 drew 0.5 A in that state with the screen on. **[OD9]**
6. Measure the DC voltage across each speaker output, and connect the speakers once it is near zero.

## Help complete this page

The three lists below are open points. If you can answer one from your own board, [open an issue on GitHub](https://github.com/ndoo/navifly-od9/issues) with the result and the labels printed on the board. Leave serial numbers out of the text and the photos.

## Not tested

These replacements need someone to fit them and report how the unit runs: **[?]**

- The TDA7388, and the TDA7851L with pin 25 intact or trimmed.
- The Panasonic EEU-FS1E222 as the supply capacitor.
- The CN3903 in place of the `CN3903C`.
- The large and small inductors.
- A TM2313 in place of the sound processor.

## Not measured

These need a multimeter, an oscilloscope or a calliper on a board: **[?]**

- The output voltage of the buck converter.
- Whether the pad of amplifier pin 25 connects to anything.
- Which circuits the supply capacitor and the two inductors belong to, and the current through the inductors.
- The pinout of the `CN3903C`, by tracing its connections.
- The inductance of the input choke.
- The sizes marked as estimates, the height of both inductors and the clearance around the supply capacitor.

## Not read

These need a clear look or photo: **[?]**

- The value on the hidden side of the supply capacitor.
- The markings on the SoC, the eMMC and the sound processor, and the last digit of the `TP995x` camera decoder.
- The pads under the small inductor.
- The gender of the GPS antenna socket.
- The labels and parts on the board of the tested OD9, which reports board ID `C2_CDAN`.
