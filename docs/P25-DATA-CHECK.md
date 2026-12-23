# Does the 5112 support P25 conventional data?

Desk research, 2026-12-18, done without a radio in hand. Short answer: **the 5100
family supports it, but only as an option, and nothing public says whether
Civil Air Patrol's radios were ordered with it.** Check each radio before relying
on it.

## What the sources say

- **5100 ES Models II/III operating manual (March 2008)**, filed online under
  model number 242-5112. Section 5.14.10, "P25 Packet Data": "P25 packet data
  transmission capability is available with model 5100 ES portables. A P25 Packet
  Data option button or menu parameter must be programmed to toggle the data mode
  on and off." It acts "as a packet data modem for a remote application connected
  ... through an RS-232 or ... SLIP connection", and the standard PCConfigure
  programming cable provides the RS-232 port (female DB9). Table 4.1 lists
  "P25 Packet Data" as a programmable option.
  [manualmachine.com copy](https://manualmachine.com/efjohnson/2425112/11376352-users-manual)
- **5100 Series operating manual (Dec 2004)**, the feasibility report's source,
  says the same with "later model 5100 portables" instead of "5100 ES". So older
  5112s may not have it at all.
- **CAP purchase.** CAP's 2006 EFJ order ($4.4 million, P25 radios and accessories)
  was announced publicly, but no public source lists which factory options were
  ordered. [RadioReference thread quoting the release](https://forums.radioreference.com/threads/civil-air-patrol-going-with-project-25-radios.47819/)
- **CAP is retiring them.** CAP's new ground team kits carry Motorola APX 4000s,
  replacing EFJ portables that CAP used for 10 to 14 years and that EFJ no longer
  supports. [CAP News](https://www.cap.news/new-ground-team-radio-kits-are-ready)

## What this means

1. Every CAP-issued 5112 is P25 capable for voice. P25 **data** is a separate
   factory option and is unconfirmed for any particular unit.
2. The check is still PCConfigure, Transfer, Read Options From Radio, looking for
   "P25 conventional data" (report section 5, Step 1). A 5100 ES (Model II/III)
   is more likely to have the feature than an early 5100.
   (The feasibility report and `DECISION.md` name BK Radio as the vendor to ask. That is wrong:
   EF Johnson was [bought by JVCKENWOOD in 2014](https://prnewswire.com/news-releases/jvckenwood-completes-acquisition-of-ef-johnson-technologies-inc-251996531.html),
   so questions go to EF Johnson / Kenwood.)
3. EFJ's end of support for CAP's radios makes the vendor route for the serial
   data format (report section 7, option 1) less likely to work. Plan on capturing
   the format from a radio instead.
4. As CAP retires these radios, surplus units may be easier to get for bench
   testing. Read the options of any unit before buying it.

## Positions from the radio's own GPS (added 2026-12-22)

The first thing to prove on a real radio is that a position it reports can become a marker
in ATAK. What is known:

- **There is a standard.** P25 Tier 1 Location Services (TIA-102.BAJB) sends positions
  radio to radio on conventional channels, formatted as NMEA 0183 text.
  [TIA announcement](https://standards.tiaonline.org/node/1870)
- **5100 series radios have GPS functions.** The 5100 ES manual lists "Display GPS" as a
  programmable button
  ([manual](https://manualmachine.com/efjohnson/2425112/11376352-users-manual)), and a later
  5100-family manual has "Viewing GPS Data" and "Sending GPS Data" sections
  ([manual](https://manualmachine.com/efjohnsoncompany/51fire/23010218-operating-manual)).
- **Not known:** whether a 5112 has GPS hardware or needs a GPS microphone, whether it sends
  Tier 1 sentences, and whether a receiving radio passes them to its serial port with the
  sender's unit id. A radio is needed to answer any of these.
- **Status messages** (up to eight preset conditions) go to a "smart console with message
  receiving capabilities" (manual section 5.14.9). Nothing says they reach the serial port, so
  there is no parser for them yet.

What the plugin does with that: it reads RMC, GGA and GLL sentences from the serial stream,
with or without framing, and draws one marker per radio. The sender's unit id is taken from an
NMEA 4.10 TAG block (`\s:<unit id>*hh\`), which is **our assumption**, not something a 5112 is
known to send. Without one, the marker is named "P25 radio (no ID)". The simulator can add a
radio that sends only its own GPS position, so this path can be seen working without hardware.
