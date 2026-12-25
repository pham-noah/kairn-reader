<img src="docs/readme/cover.png" alt="Kairn — offline EPUB-lukija Androidille. Toisella näytöllä kirjahylly täynnä kansia, toisella musta lukusivu mustalla pohjalla." width="100%">

**Offline EPUB-lukija Androidille.** Kirjastosi, muistiinpanosi ja lukusijaintisi pysyvät puhelimessasi.

<p align="center">
<a href="README.md">English</a> · <a href="README.es.md">Español</a> · <b>Suomi</b> · <a href="README.ja.md">日本語</a> · <a href="README.vi.md">Tiếng Việt</a> · <a href="README.zh-CN.md">简体中文</a>
</p>

<p>
<a href="https://github.com/pham-noah/kairn-reader/releases/latest"><img alt="Uusin julkaisu" src="docs/readme/badge-release.svg"></a>
<img alt="Android 8.0 tai uudempi" src="docs/readme/badge-android.svg">
<img alt="443 testiä, 0 epäonnistumista" src="docs/readme/badge-tests.svg">
<img alt="Apache-2.0" src="docs/readme/badge-licence.svg">
<img alt="Ei telemetriaa, ei tiliä, ei Play Services -palveluita" src="docs/readme/badge-telemetry.svg">
<a href="https://discord.gg/tz42eZyNtD"><img alt="Discord" src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&labelColor=555&logo=discord&logoColor=white"></a>
</p>

<p><a href="https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk"><img alt="Lataa Kairn 1.3.3 — allekirjoitettu APK, 6,3 MB" src="docs/readme/button-download.svg"></a></p>

Kairn lukee kirjat, jotka sinulla jo on. Ei tiliä, ei tilausta, ei mitään tuotavaa: osoita se kansioon tai anna sen löytää
laitteessa jo olevat EPUB-tiedostot. Android 8.0 tai uudempi.

| **Kirjat pysyvät sinun** | **Ääneen lukeminen, kunnolla** | **Tehty tarkistettavaksi** |
| --- | --- | --- |
| Kirjat tunnistetaan sisällöstään, joten tiedoston uudelleennimeäminen tai siirtäminen säilyttää jokaisen korostuksen ja lukusijaintisi. Sijainnit, muistiinpanot ja asetukset ovat tavallisia tiedostoja sovelluksen kansiossa, yksi per kirja — mitään ei tarvitse viedä ulos, koska mitään ei ole piilotettu. | Puhelimen oma puhesynteesi lukee siitä, missä olet, seuraavaan lukuun asti, antaa jokaiselle luvun nimelle oman äänen, merkitsee luettavan virkkeen ja jatkaa lukemista näytön ollessa lukittuna. 0,6×–2,0×, kirjakohtaisesti. | 443 testiä ajetaan jokaisella muutoksella, instrumentoitu testisarja ajetaan oikealla laitteella ja [SPEC_STATUS.md](SPEC_STATUS.md) kirjaa, mitä mitattiin, millä ja milloin — myös ne luvut, jotka menivät väärään suuntaan. |

<p align="center">
<img src="docs/readme/library.png" width="29%" alt="Kirjasto tummassa teemassa: Library-otsikko, All-, Want-, Reading- ja Finished-suodattimet, Continue reading -hylly, jossa Pride and Prejudice on 6 prosentissa, ja kolmen sarakkeen kansiruudukko sekä sen alla kirjamäärä- ja lajittelupalkki.">
<img src="docs/readme/reader.png" width="29%" alt="Lukija näyttää Pride and Prejudicen mustalla mustalla pohjalla: luvun teksti täyttää sivun ja alareunan palkissa ovat kirjan nimi, 8 t 32 min jäljellä, edistymisliukusäädin sekä More- ja Read aloud -painikkeet.">
<img src="docs/readme/library-ja.png" width="29%" alt="Sama kirjasto japaniksi: otsikko on ライブラリ, suodattimet 読みたい 0, 読書中 1 ja 読了 1, hyllyn otsikko 最近読んだ順, ja jokaisen kannen edistyminen näkyy muodossa 10%読了 ja 42%読了; kirjojen nimet pysyvät omilla kielillään.">
</p>

<p align="center"><sub><b>Vasen:</b> kirjasto, tumma teema. <b>Keskellä:</b> lukeminen täysin mustalla sivun sävyllä — alareunan palkki
näyttää jäljellä olevan ajan omalla lukemisnopeudellasi, ei sivumäärää. <b>Oikea:</b> sama hylly japaniksi, yhtenä kuudesta
kielestä joilla se julkaistaan: English, Español, Suomi, 日本語, Tiếng Việt, 简体中文. Kaikki kolme ovat sovelluksen
kuvakaappauksia, piirretty sillä emulaattorilla, jolla testit ajetaan.</sub></p>

## Mitä se tekee

- **Lukee EPUB-tiedostoja ilman palvelinta välissä.** Osoita se kansioon tai anna sen etsiä laitteen EPUB-tiedostot; se avaa
  ne [Readiumilla](https://github.com/readium/kotlin-toolkit), puhelimessa, offline.
- **Lukee ääneen.** Järjestelmän puhesynteesi, hahmojen omat äänet, lukemista seuraava virkkeen merkintä, toisto näyttö
  sammutettuna ja uniajastin, joka pysähtyy valitsemaasi aikaan tai luvun loppuun.
- **Pitää lukusijaintisi ja muistiinpanosi.** Korostukset, muistiinpanot, kirjanmerkit, lukusijainnit ja tilastot — tiedostoina
  kirjojen vieressä, kansiossa, jonka avaat millä tahansa tiedostonhallinnalla.
- **Löytää asiat.** Haku nimistä ja jokaisen kirjan sisältä, välimuistiin ensimmäisen kierroksen jälkeen; sisällysluettelo,
  alaviitteet ja niistä "palaa takaisin" -nappi, koko kirjan edistymisliukusäädin.
- **Saa kirjat sisään mistä tahansa.** Raahaa EPUB-tiedostoja tietokoneen selaimessa avautuvalle sivulle Wi-Fi:n yli, tai
  selaa Calibre-sisältöpalvelinta tai mitä tahansa OPDS-luetteloa ja lataa kirja, kun haluat.
- **Näyttää siltä kuin luet.** Viisi sivun sävyä aina täysin mustaan asti, kolme mukana tulevaa kirjasinta, oma sivun ja
  tekstin väripari, automaattinen vieritys, kaksipalstaiset sivut tabletilla ja yöaikataulu, joka päättää teeman kellosta
  eikä puhelimen arvauksesta.

<details>
<summary><b>Kaikki muu, mitä se tekee</b></summary>

**Lukeminen.** Sivu tai vieritys, automaattinen vieritys kirjakohtaisella nopeudella; se pysähtyy, kun sormesi on sivulla, ja
jatkaa, kun nostat sen. Tekstin koko, rivin ja kappaleen väli, marginaalit, tasaus, tavutus ja pystysuora teksti —
kirjakohtaisesti, yhdellä toiminnolla kirja takaisin oletuksiisi ja Lukemisen oletukset -näyttö, joka päättää, millä
koskemattoman kirjan avautuvat. Lämmin valo; kirkkaus vain tälle sovellukselle tai järjestelmästä; koko näyttö. Jäljellä oleva
aika laskettuna kirjan todellisesta sanamäärästä ja omasta lukemisnopeudestasi. Valitse tekstinpätkä kopioidaksesi, korostaaksesi,
kommentoidaksesi, jakaaksesi pelkkänä tekstinä tai katsoaksesi sanan sanakirjasovelluksessa, joka sinulla jo on — Jaa ja Katso
ovat valintatyökalurivillä ja kumman tahansa voi kytkeä pois.

**Kirjasto.** Ruudukko tai lista; sarjaan kuuluva kirja kertoo, monesko osa se on, ja Sarja on lajittelujärjestys, joka pitää
sarjan omassa järjestyksessään; "Continue reading" -hylly, jossa on kunkin kirjan edistyminen ja milloin viimeksi olit siinä;
lajittelu, lukutila, kokoelmat ja tunnisteet, jotka voi nimetä uudelleen tai poistaa; useita kirjoja yhteen kokoelmaan tai
yhteen tunnisteeseen kerralla; valvotut kansiot; luodut kannet kirjoille, joilla ei ole kantta; "Avaa sovelluksella" mistä
tahansa tiedostonhallinnasta. Pitkä painallus kirjasta avaa **Tietoja tästä kirjasta**: sarja, kuvaus, kustantaja, päivä, kieli
ja tiedostokoko, sekä kirjaan kuuluvat toiminnot.

**Muistiinpanot ja varmuuskopio.** Kuusi korostusväriä, valinnan päälle kirjoitettu ja myöhemmin muokattu muistiinpano, yksi
kirjanmerkki lukua kohti, kirjakohtainen lista, josta hypätä, kumoa poistetulle korostukselle, muistiinpanolle tai
kirjanmerkille, Markdown-vienti. Kindlen korostukset tulevat Kindlen omasta `My Clippings.txt`-tiedostosta, sijoitettuna
etsimällä jokainen lainaus kirjasta. Lukuhistoria pitää kirjaa päivittäisistä minuuteista, putkesta ja luettujen kirjojen
määrästä. Varmuuskopio on yksi zip, halutessasi kirjojen tiedostot mukana; palautus yhdistää tai korvaa. Osoita Asetukset
kerran kansioon, ja varmuuskopio saapuu sinne muutaman päivän välein itsestään, uusimmat muutamat säilyttäen.

**Kirjojen tuonti.** Lisätäksesi kirjoja samassa Wi-Fi-verkossa olevalta tietokoneelta avaa siirtosivu ja pudota EPUB-tiedostot
siihen selaimesta; osoitteessa on nelinumeroinen koodi, eikä mikään muu verkossa yllä siihen. **Luettelo** toimii toisin päin:
lisää Calibre-sisältöpalvelimesi osoite (tai mikä tahansa OPDS-luettelo) ja selaa sen hyllyjä puhelimesta, ladaten kirjan
vasta, kun napautat sitä. Käyttäjänimi ja salasana pysyvät tässä puhelimessa eivätkä päädy mihinkään varmuuskopioon.

**Kielet.** English, Español, Suomi, 日本語, Tiếng Việt ja 简体中文, vaihdettavissa Asetuksista poistumatta sovelluksesta,
"Järjestelmä" antaa valinnan takaisin puhelimelle. Valinta säilyy uudelleenkäynnistyksen yli.

</details>

## Kuinka nopeasti kirja avautuu

EPUB-tiedoston avaamisen hidas osa on selvittää, mistä sen sivut alkavat. Kairn mittaa sen kerran, ensimmäisellä avauskerralla,
kirjoittaa tuloksen kirjan viereen, ja jokainen myöhempi avaus ohittaa sen kierroksen.

| Mikä | Mitattu |
| --- | --- |
| *Frankensteinin* (78 201 sanaa) ensimmäinen avaus | 3 359 ms, kerran — 212 sijaintia 2,7 KB:n tiedostoon |
| Saman kirjan toinen avaus | **1 001 ms**, kun ennen välimuistia se oli 1 440 ms |
| Liukusäätimen vetäminen noin 65 %:iin uudelleen avatussa kirjassa | osuu sijaintiin 133 / 212 — tallennettu tiedosto navigoi, se ei ole sivumäärä |
| Vioittunut välimuistitiedosto | mittaa kirjan uudelleen ja kirjoittaa sen uudestaan: hidas, ei koskaan rikki |

Kirja, jonka välimuisti puuttuu, on vioittunut tai vanhentunut, maksaa yhden kierroksen. Poista `PositionsCache`, niin
tallennetut listat poistuvat itse.

<details>
<summary><b>Miten ne mitattiin, ja miten tarkistat ne puhelimellasi</b></summary>

Jokainen yllä oleva luku on sovelluksen omasta lokista tuleva `KairnPerf`-rivi, kirjattuna [SPEC_STATUS.md](SPEC_STATUS.md)
-tiedostoon — ei sekuntikello näyttötallenteen päällä. Kirja on Project Gutenbergin *Frankenstein*, 78 201 sanaa; laite on
Pixel-luokan emulaattori, jolla instrumentoitu sarja ajetaan, joten lue luvut kustannuksen muotona, älä lupauksena omasta
puhelimestasi.

    adb logcat -s KairnPerf      # positions n=… cached, openBook …ms, per book

Puhesynteesi mitataan samalla tavalla: moottorin sidonta (2 855 ms sillä emulaattorilla) ajetaan pääsäikeen ulkopuolella, joten
lukija on käytettävissä sen aikana, ja luvun ensimmäinen ääni tulee 233 ms luvun jaon jälkeen.

</details>

## Asennus

**[Lataa allekirjoitettu APK](https://github.com/pham-noah/kairn-reader/releases/latest/download/Kairn-1.3.3.apk)** —
6,3 MB, versio 1.3.1, Android 8.0 tai uudempi.

Kolme napautusta: avaa linkki puhelimessa, salli kerran asennus selaimesta, asenna. Jokainen julkaisu on allekirjoitettu samalla
omistetulla avaimella, joten se asentuu edellisen päälle ja kirjastosi, lukusijaintisi ja asetuksesi säilyvät.

Asennettuaan Kairn päivittää itsensä: Asetukset › Tietoja › **Tarkista päivitykset** (oletuksena päällä, kerran päivässä)
tarjoaa uuden APK:n, lataa sen, vertaa sitä julkaisun ilmoittamaan kokoon ja antaa sen Androidin omalle asentajalle.

<details>
<summary><b>F-Droid ja itse kääntäminen</b></summary>

**F-Droid:** ei vielä päävarastossa — se julkaistaan, kun projektilla on se historia, jota sen arvioijat pyytävät.

Julkaisuavain ei ole repossa eikä sitä saa kadottaa: vain se voi asentua olemassa olevan asennuksen päälle. Julkaisun
kokoaminen ottaa `storeFile`, `storePassword`, `keyAlias` ja `keyPassword` tämän repon ulkopuolisesta
`keystore.properties`-tiedostosta, johon osoitetaan `KAIRN_KEYSTORE_PROPS`-muuttujalla; ilman sitä se epäonnistuu, ellei
`-PallowUnsigned`-valitsinta anneta, ja sillä CI ja F-Droid kääntävät.

</details>

## Yksityisyys

Kairn ei tee yhtään lähtevää pyyntöä, ellet käynnistä Wi-Fi-siirtoa, lataa lisäämästäsi luettelosta tai jätä päivityksen
tarkistusta päälle. Analytiikka: ei mitään. Kaatumisraportit: ei mitään. Tilit: ei mitään.

Siirtopalvelin vain kuuntelee — tietokone tekee pyynnön, palvelin elää vain sen näytön ollessa auki, eikä se vastaa ilman
näytöllä näkyvää koodia. Väärä arvaus laitetaan odottamaan, ja odotus on jaettu, joten kuusitoista rinnakkaista pistoketta ei
käy nelinumeroista koodia läpi minuutissa.

<details>
<summary><b>Mitä puhelimesta lähtee ja mihin luvat ovat</b></summary>

Päivityksen tarkistus on enintään yksi pyyntö päivässä osoitteeseen `api.github.com`, joka kysyy
[github.com/pham-noah/kairn-reader](https://github.com/pham-noah/kairn-reader) -repon uusinta julkaisua. Se lähettää
sovelluksen nimen ja version käyttäjäagenttina eikä mitään muuta — ei asennustunnistetta, ei laitetunnistetta, ei
käyttötietoja. Sillä on oma kytkin Asetuksissa; pois päältä se ei avaa yhtään lähtevää yhteyttä.

`INTERNET` pyydetään, koska pistoke tarvitsee sen jo kuunnellakseen. `MANAGE_EXTERNAL_STORAGE` on valinnainen: se antaa
skannauksen nähdä laitteessa jo olevat EPUB-tiedostot, ja kansiovalitsin kattaa kaiken muun.

</details>

## Konepellin alla

Kotlin, Compose ja Readium, ilman palvelinta missään kohtaa polkua — ja avoin kirjanpito siitä, mitä mitattiin, millä ja milloin.

<details>
<summary><b>Miten se on tehty</b></summary>

Kotlin ja Compose SDK 36:ta (Android 16) vasten AGP 8.11.1:llä ja Kotlin 2.1.0:lla, sekä Readium Kotlin Toolkit 3.0.0
EPUB-tiedostojen jäsentämiseen ja sivutusun — ei omisteisia riippuvuuksia, ei Play Services -palveluita. Kirjat ovat
lukijan valitsemassa kansiossa; kaikki, mitä Kairn niistä tietää, on tavallista JSONia niiden vieressä, kirjoitettuna yhdelle
sarjallistetulle IO-suorittimelle, jotta muokkausten purske ei voi lomittua. Sijainnit, pienoiskuvat ja hakuindeksi ovat
välimuisteja: jokainen on rakennettavissa uudelleen kirjasta itsestään, minkä vuoksi vioittunut sellainen on hidas eikä
kohtalokas.

`tools/` sisältää tarkistukset: `gate.sh` ajaa testisarjan, lintin ja näytöt (JAVA_HOME asetettuna JDK:hon, jonka wrapper
hyväksyy, jotta kenenkään ei tarvitse arvata), `check_translations.py` vaatii avainten vastaavuuden, muotoiluargumentit ja
monikkoluokat, `round.sh` ja `maestro.sh` ajavat sovellusta laitteella.

**Testit, tänään:** 443 testiä 49 luokassa, 0 epäonnistumista — niistä 384 ajetaan oletuksena ja 59 kuvakaappauskohtausta
pysyy ohitettuina, ellei `KAIRN_SHOTS=1` pyydä niitä. Se ajo on `tools/gate.sh full`, 19.12.2026, sillä puulla, joka julkaisi
1.3.1:n.

    python3 tools/gate.sh quick     # JVM-testisarja (443 testiä)
    python3 tools/gate.sh device    # instrumentoitu sarja, puhelimessa tai emulaattorissa
    python3 tools/gate.sh full      # testit + lint + kokoaminen
    python3 tools/gate.sh fast      # vain käännös, kun haluat tietää, kääntyykö se

</details>

<details>
<summary><b>Mitä seuraavaksi</b></summary>

**Käännökset.** Kaikki viisi on kirjoitettu, ja jokainen tiedosto luettiin rivi riviltä englanninkielistä vasten. Vielä puuttuu
joku, joka on kasvanut niiden kanssa, lukemassa sovelluksen kerran — äidinkielinen vietnamilainen lukija olisi arvokas. Jokainen
käyttäjälle näkyvä merkkijono on resurssi ja jokainen määrä on monikko, joten seuraava kieli on yhden `values-xx/strings.xml`
päässä.

**F-Droid**, kun projektilla on se historia, jota sen arvioijat pyytävät.

</details>

## Tila

Nuori ja yhden ihmisen työtä, julkaistu sitä mukaa kun se tuli tarpeeksi hyväksi käyttää: 1.3.1 on nykyinen julkaisu ja jokainen
tähänastinen julkaisu on ollut oikea — allekirjoitettu, edellisen päälle asennettu, ja julkaisumuistiinpanot kertovat, mikä
muuttui. Se ei ole kauppasovellus, se ei ole vielä F-Droidissa, ja käännökset kaipaavat äidinkielisiä lukijoita. Ne ovat ne
rehelliset rajat.

## Kiitokset

[Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) (BSD-3-Clause) tekee EPUB-työn ja AndroidX (Apache-2.0)
kaiken sen ympärillä. Literata ja Manrope ovat upotettuja kopioita kirjasimista, joita Kairnin oma käyttöliittymä käyttää,
molemmat SIL Open Font License -lisenssin alla. Libron on © Nico Verbruggen, rakennettu Readerlyn ja Newsreaderin päälle,
myös OFL; sen lisenssi ja tekijänoikeusilmoitus kulkevat APK:ssa hakemistossa `assets/fonts/`.

## Lisenssi

Apache-2.0 — katso [`LICENSE`](LICENSE) ja [`NOTICE`](NOTICE).

---

<sub>Tämä README on käännös englanninkielisestä alkuperäisestä; korjaukset ovat tervetulleita issuen kautta.</sub>
