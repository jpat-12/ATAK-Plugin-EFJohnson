# EFJ P25 Link for TAKX 5.8

The desktop version of the ATAK plugin: the same radio link (`../core`), in a TAKX side panel.
It has only run against the **simulated radio**, and it hasn't been opened in TAKX yet.

## Build

You need JDK 17 or newer and an installed TAKX 5.8.0. The plugin compiles against the jars inside it.

```bash
cd TAKX5.8
./gradlew build -PtakxInstallDir="C:/Program Files/TAKX-CIV"
./gradlew install -PtakxInstallDir="C:/Program Files/TAKX-CIV"   # copies the jar to TAKX's plugins folder
```

Without a TAKX install, `./gradlew build` compiles against `takx-api-stubs/`: hand-written, empty
versions of the few TAKX types used here. That is enough to run the tests, but don't install that jar.

## Use

1. Start TAKX and open **EFJ P25 Link** from the toolbar.
2. Leave **Connection** on *Simulated radio* and press **Start link**. The `SIM-` units appear on the map.
3. For a real radio, pick *USB serial* and the cable's port. See the repository README for what still
   has to be confirmed about the radio first.

## Checking the TAKX calls

The stubs could drift from the real API. `tools/check_takx_api.py` compares every TAKX call in the
compiled plugin with the javadoc jar from the TAKX SDK:

```bash
./gradlew classes
python3 tools/check_takx_api.py <path to>/deployment-5.8.0-javadoc.jar
```
