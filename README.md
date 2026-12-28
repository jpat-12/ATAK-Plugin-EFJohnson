# EF Johnson 5112 ATAK Plugin

Send positions, chat and map points between ATAK devices over a **VHF radio**, with no internet, phone signal or server.
An Android device running ATAK, or a computer running TAKX, is wired to an EF Johnson 5112 portable radio, and the radio carries the data to every
other radio on the channel.

> **Not ready for field use.** This is a development build (v0.1.2) for developers. There is no download, and it
> hasn't been run in ATAK or TAKX or connected to a real radio. It works with a **simulated radio** so the design can be tried
> first.

## What it looks like

![Simulated ATAK screen. On the left, a made-up map with ALPHA 1, SIM-1, SIM-2, SIM-3 and P25 SIM-GPS. On the right, the EFJ P25 Link pane: a green Simulated radio status, message counts, a Stop link button and the radio, sending and simulator settings.](docs/images/atak-pane.png)

*The plugin in ATAK, linked to the simulated radio with three simulated units. Simulated: the plugin's own screen layout beside a made-up map. No real radio was used.*

<img src="docs/images/takx-panel.png" width="380" alt="The TAKX panel, linked to the simulated radio: status, message counts, a Stop link button and the radio, sending and simulator settings.">

*The panel for TAKX on a computer, also on the simulated radio. Made-up data, drawn outside TAKX.*

**The words used here**

| Word | Meaning |
|---|---|
| **ATAK** | Team Awareness Kit for Android: a map app that shows a team where everyone is |
| **TAKX** | The desktop version of TAK, for Windows, Linux and macOS |
| **Plugin** | An add-on for ATAK or TAKX |
| **PLI** | Position Location Information: where you are |
| **CoT** | Cursor on Target: the message format ATAK uses |
| **P25** | The digital radio standard that public-safety radios use |

**What you can do today**

- **Try the core without a radio or the ATAK SDK.** You need JDK 17 and git:

  ```bash
  git clone https://github.com/jpat-12/ATAK-Plugin-EFJohnson.git
  cd ATAK-Plugin-EFJohnson
  ./ATAK5.6/gradlew -p core test
  ```

- **Build the plugin** and run it with simulated units: see [Compilation](#compilation).
- **Check whether your radio could work:** see [Status](#status) and [Equipment required](#equipment-required).

_________________________________________________________________
## PURPOSE AND CAPABILITIES

From [`FEASIBILITY_REPORT.md`](FEASIBILITY_REPORT.md), as built in v0.1.2:

- Sends a compact position report (PLI) from the self marker every 10 to 120 s (30 s
  default), and the chat and map items the user sends, taken from ATAK's pre-send hook
  with device-only details removed.
- Queues by priority (PLI, then chat, then map data). A newer version of a waiting message
  replaces the older one, so only the latest position or marker edit uses airtime.
- Wraps each message in a 3-byte header (magic `0xEF`, version, flags), gzips it when that
  makes it smaller, and frames it with SLIP or length + CRC-16.
- Paces transmissions: a duty-cycle limit (50% default), a listen-first hold-off after
  hearing traffic, and random jitter so stations do not key up together.
- Receives CoT from other radios on the same channel, checks it (no DOCTYPE or entities,
  32 KB limit after decompression, duplicates and our own echoes dropped) and injects it
  into ATAK.
- Uses whatever channel the operator selects on the radio's channel knob. The plugin does
  not change channels.
- Status pane: link state, messages and bytes sent and received, airtime, queue depth,
  last heard, errors. Settings: radio (simulated or USB serial), framing, serial speed,
  PLI interval, compression, whether to send chat and map items, number of simulated units.
- Reads positions that other radios send from their own GPS (NMEA RMC, GGA and GLL) and shows
  each radio as a marker. How a real 5112 passes these on is not confirmed.
- Simulator: a shared channel with airtime, collisions and random loss, and 0 to 5
  fabricated units walking around your position, each with its own simulated radio.

Everything sent goes to every radio on the channel, including messages ATAK addresses to
one contact. It is in the clear unless the channel itself is encrypted.

The channel is single-hop broadcast: every radio on the same frequency and NAC hears every
other one. It is not a routed multi-hop mesh.

_________________________________________________________________
## STATUS

**Development build, simulated radio only (v0.1.2).** The plugin is written and its core
logic is unit-tested, but it has not yet been built into an APK, run in ATAK or TAKX, or connected
to a real 5112. It runs against a **simulated radio** with fabricated units (`SIM-1`,
`SIM-2`, ...) so the queue, framing, pacing and status screen can be used before a radio is
available. The go/no-go summary is in [`docs/DECISION.md`](docs/DECISION.md); desk research
on whether 5112s have the data option is in [`docs/P25-DATA-CHECK.md`](docs/P25-DATA-CHECK.md).

Two things must be confirmed before the USB serial transport can work with a real radio:

1. The radio has the **P25 conventional data** factory option. Check it with PCConfigure
   (Transfer → Read Options From Radio).
2. The byte-level framing used on the radio's RS-232 port in data mode. The operating
   manual does not document it. The plugin offers SLIP (the working guess) and a
   length-plus-CRC framing as a setting, so a confirmed format may only need a setting
   change, or one new `FrameCodec`.

_________________________________________________________________
## PORTS REQUIRED

This plugin uses no IP ports. Everything goes through the serial link to the radio and
then over the air.

| Link | Interface | Settings (from the report) |
|---|---|---|
| Tablet ↔ USB-serial adapter | USB OTG (Android USB host mode) | No root required |
| USB-serial adapter ↔ radio | RS-232, DB9, via the radio's side accessory connector | 9600 8N1 assumed. The serial rate in data mode is **not confirmed** (9600 or 19200 likely) |
| Radio ↔ radio | VHF P25 conventional, packet data | 9600 bps over the air; same frequency and NAC on all radios |

Android permission: USB host access (`android.hardware.usb`).

_________________________________________________________________
## EQUIPMENT REQUIRED

Per station (two stations for any over-the-air test):

- **EF Johnson 5112** (VHF 5100 series) with factory options **P25 conventional
  operation** and **P25 conventional data**, programmed with at least one P25
  conventional channel with data enabled and a P25 Packet Data option button.
- **EFJ programming cable 023-5100-970** (USB) or **023-5100-920** (serial). Either one
  presents a female DB9 RS-232 connector to the external device.
- **USB-serial adapter with an FTDI FT232R chip.** The report advises avoiding CH340.
- **USB OTG adapter** for the tablet's USB-C or Micro-USB port.
- **Android tablet or phone** that supports USB OTG host mode and runs ATAK-CIV.

For radio setup:

- A Windows PC with **PCConfigure** to read the radio's options and program the data
  channel.

_________________________________________________________________
## EQUIPMENT SUPPORTED

- Radio: EF Johnson 5112 (5100 series, VHF). Other 5100 portables with the P25 Packet Data
  option may work but have not been examined.
- Serial adapters supported by `usb-serial-for-android` (FTDI, Prolific PL2303, Silabs
  CP210x, CH340). FTDI FT232R is recommended.

_________________________________________________________________
## COMPILATION

One folder per TAK client, all sharing the radio logic in `core/`:

| Folder | What it builds | What you need |
|---|---|---|
| `core/` | The shared radio logic: plain Java 17, no TAK classes. Framing, queue, pacing, position parser, simulator | JDK 17 |
| `ATAK5.6/` | The ATAK plugin for ATAK-CIV **5.6.0** | Android SDK and the ATAK-CIV 5.6.0 SDK (a free download from [tak.gov](https://tak.gov)) |
| `ATAK5.7/` | The same ATAK plugin, built for ATAK-CIV **5.7.0**. A 5.6 build will not load in 5.7 | Android SDK and the ATAK-CIV 5.7.0 SDK |
| `TAKX5.8/` | The TAKX plugin for TAKX **5.8.0**: see [its README](TAKX5.8/README.md) | An installed TAKX 5.8.0 |

- **Tests:** `./ATAK5.6/gradlew -p core test` needs no SDK. CI runs it, and builds the TAKX plugin
  against stand-in API stubs.
- **ATAK plugin:** go into `ATAK5.6/` or `ATAK5.7/`, copy `local.properties.example` to
  `local.properties`, point it at the SDK, put the SDK's `main.jar` in `app/libs/` (gitignored), then
  run `./gradlew assembleCivDebug`. The APK is not built in public CI, because the SDK is
  licence-restricted.
- **Version:** the `VERSION` file sets it for every client.

The ATAK builds pull `usb-serial-for-android` 3.11.0 from JitPack, restricted to that one group.
The debug build signs with `app/build/android_keystore`; copy the SDK's template debug
keystore there. The TAKX build pulls `jSerialComm` 2.11.0 (used under Apache 2.0) from Maven Central.

_________________________________________________________________
## DOCUMENTS

| File | Contents |
|---|---|
| [`docs/DECISION.md`](docs/DECISION.md) | Go/no-go options and the first integration path to try |
| [`docs/P25-DATA-CHECK.md`](docs/P25-DATA-CHECK.md) | Desk research: do 5112s have the P25 data option? |
| [`FEASIBILITY_REPORT.md`](FEASIBILITY_REPORT.md) | Full feasibility research (hardware, data mode, plugin design, risks) |
