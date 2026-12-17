# Decision: build the EF Johnson 5112 ATAK plugin?

Summary of [`FEASIBILITY_REPORT.md`](../FEASIBILITY_REPORT.md) (June 8, 2026), written as a
decision for Jon. Nothing here is new research. Where this page goes beyond the report, it
says so.

## The short answer

**Conditional go.** The report finds the idea feasible. The 5112 can act as a P25 packet
data modem behind its side accessory connector, and an ATAK plugin can feed it CoT over a
wired serial link, with no cloud service and no subscription (report §1, §2, §4). Two
unknowns decide whether this works at all, and neither one needs code to resolve:

1. **Is the "P25 conventional data" factory option enabled on this radio?** It is a
   factory option, not field-upgradable (report §5, Step 1). This is the blocking risk.
2. **What is the byte-level framing on the RS-232 port in data mode?** The operating
   manual does not document it (report §7). The report's working guess is SLIP.

Spend the few hours of Phase 0 (report §8) before writing any plugin code.

## Options

| Option | What it means | Cost before you learn something | When to choose it |
|---|---|---|---|
| **A. Gated go (recommended)** | Do Phase 0 (read radio options in PCConfigure, program one P25 data channel, cable test from Android with a serial terminal), then Phase 1 (get the framing spec from BK Radio, or capture it). Start the plugin only if both pass. | About 1–2 hours for Phase 0 plus cables (~$20–30 if the programming cable is already owned), then 1–5 days for Phase 1 (report §1.3, §8). | Default. It bounds the spend at the blocking risk. |
| **B. Parallel go** | Do option A, and at the same time scaffold the plugin with a loopback or simulated serial transport, so the CoT queue, framing layer and UI exist when the radio side is proven. | Same as A, plus the plugin scaffold work (2–3 days in the report's Phase 2), which may be wasted if Step 1 fails. | Only if there is spare development time and the CoT-over-serial layer is wanted for other radios anyway. |
| **C. No-go for now** | Stop here. | Nothing. | If PCConfigure shows the data option is absent and BK Radio cannot enable it, or if the framing cannot be obtained or captured. |

If Step 1 fails, the report's path is to ask EF Johnson / BK Radio about enabling the
option by serial number (report §5). Option C is the right call if they cannot.

## The one integration path to try first

The report's wired path, in P25 **conventional** mode (not trunked, report §2.3):

```
Android tablet running ATAK (USB OTG host)
  → USB OTG adapter
  → FTDI FT232R USB-serial adapter (DB9 RS-232)
  → EFJ programming cable 023-5100-970
  → 5112 side accessory connector, radio in P25 Packet Data mode
  → VHF P25 conventional channel, 9600 bps over the air
```

First test, before any plugin code (report §5 Step 5, §7): connect the chain, turn on
P25 Packet Data mode on the radio, open a serial terminal on Android at 9600 8N1, and
check that the adapter is detected and the radio responds. Then test the SLIP framing
guess. Once framing is known, the plugin needs two paths, CoT out and CoT in, using
`usb-serial-for-android` (report §3.3–3.4).

Leave other bearers (Bluetooth, trunked P25, multi-hop relay) until this works. The
report treats the channel as single-hop broadcast and says that is enough for PLI and
chat (report §2.4).

## What the report does not settle (for Jon to decide or check)

These points go beyond the report.

- **Starting codebase.** The report suggests forking the Meshtastic ATAK plugin (report §8
  Phase 2). Jon's plugins are meant to start from the TAK development template
  (`TAK-Template-AgentWorkspace`, ATAK starter). Starting from the template and *borrowing
  the pattern* from Meshtastic/Akita avoids inheriting their build setup. Confirm the
  licence of any code actually copied. The report says Apache 2.0, and that was not
  re-checked here.
- **SDK source.** The report links the ATAK-CIV GitHub repository. Jon's other plugins are
  built against the ATAK-CIV SDK downloaded from tak.gov. Use the same SDK version as
  those plugins.
- **Which channels may carry data.** The report covers programming a data channel
  (report §5 Step 2) but not which frequencies the unit is authorised to use for data.
  That needs an answer from whoever manages the radio programming before any
  over-the-air test.
- **Over-the-air confidentiality.** CoT carries positions and chat. The report does not
  say whether the data channel is encrypted. Decide whether clear-text PLI on that
  channel is acceptable.
- **NAC.** The report suggests `0x293` as a CAP default (report §5 Step 2). `0x293` is
  the generic P25 default NAC. Use whatever NAC the target channels actually use.
- **Throughput.** The report estimates about 960 bytes/s of payload and says PLI every 30 s
  is a safe default with several units (report §3.5). Treat that as an estimate and
  measure it in the report's Phase 4 field test.
