# GameShelf – PSP II užduotis (veikiantis prototipas)

**Tema:** Fizinių kompiuterinių žaidimų parduotuvės sistema. Pagrindinis modulis – krepšelio apdorojimas, kainos apskaičiavimas ir užsakymo patvirtinimas.

## Reikalingi įrankiai

- **Java JDK 21** (`java -version`)
- **Apache Maven 3.9.x** (`mvn -version`), internetas pirmam bibliotekų parsisiuntimui
- Interneto naršyklė
- Pasirinktinai: **IntelliJ IDEA** projektui atidaryti
- Numatytoji DB – **H2 failinė duomenų bazė**, veikia be atskiro DB serverio. Norint PostgreSQL: PostgreSQL 16+ ir `postgres` profilis (žr. žemiau).

## Paleidimas (viena komanda)

Projekto aplanke terminale:

```bash
mvn spring-boot:run
```

Atidaryti **http://localhost:8080/**. Pirmą kartą sistema sukuria lenteles ir įdeda demo duomenis. Jie išsaugomi `data/` aplanke ir išlieka po perkrovimo. Norint atkurti pradinius likučius, **sustabdyti programą** ir ištrinti `data/` aplanką.

## Testų paleidimas

```bash
mvn test
```

Testai naudoja atskirą H2 duomenų bazę atmintyje. Apima 9 atvejus: 10 % komplektą, konkuruojančią 15 % nuolaidą, pristatymo ribą, nepakankamą likutį, PEGI amžių, dovanų čekį, čekio viršijimą, klientų izoliaciją, pasikartojančias krepšelio eilutes.

## Demo duomenys

| Parduotuvė / tenantId | Pirkėjai | Žaidimai | Čekiai |
|---|---|---|---|
| `1` Vilnius | `101` pilnametis, `102` nepilnametis | `1` Astro Bot 60 € NEW PS5 (5 vnt.), `2` Gran Turismo 7 40 € NEW PS5 (5), `3` Sackboy 20 € NEW PS5 (5), `4` Resident Evil Village 25 € USED PEGI18 (1), `5` 50 € (3), `6` 49,99 € (3) | `DOVANA30` (30 €), `DOVANA150` (150 €) |
| `2` Kaunas | `201` pilnametis | `21` Zelda 59,99 € NEW SWITCH (4), `22` Mario Kart 25 € USED SWITCH (2) | `KAUNAS20` (20 €) |

Būklės reikšmės: `NEW` – naujas; `USED` – naudotas. Pristatymas: `COURIER` – kurjeris, `PICKUP` – atsiėmimas.

## Verslo taisyklės (pagal I kursinio dalį)

1. Bet kurios eilutės trūkstamas likutis atmeta **visą** užsakymą ir nekeičia likučių.
2. PEGI 18 negalima parduoti jaunesniam nei 18 m. pirkėjui (amžius pagal gimimo datą).
3. **10 %** visai sumai už bent **3 skirtingus tos pačios platformos** žaidimus ARBA **15 %** tik naujų žaidimų kainai su `ZAIDIMAI15` – parenkama didesnė eurais; nuolaidos nesumuojamos.
4. Dovanų čekis atimamas **po procentinės nuolaidos**, neviršijant likusios sumos. Demo čekis panaudojamas vieną kartą; likusi dalis nepereina.
5. Kurjeris: **3,99 €**, jei suma po nuolaidų mažesnė nei **50,00 €**; kitu atveju arba atsiimant – **0,00 €**.
6. Skaičiai skaičiuojami `BigDecimal`, centai apvalinami `HALF_UP`.
7. Užsakymo, krepšelio eilučių, čekio ir likučių operacijos vyksta **vienoje DB transakcijoje**. `UPDATE ... WHERE tenant_id=? AND stock>=?` apsaugo nuo neigiamų likučių ir konkuruojančių užsakymų; DB turi `CHECK (stock >= 0)`.

## Demonstravimo eiga dėstytojui

1. Atidaryti `http://localhost:8080/`, parduotuvė **Vilnius**, pirkėjas **101**.
2. Paspausti **Parinkti 3 PS5 žaidimus** ir **Patvirtinti užsakymą** be kodo: `120,00 € − 12,00 € + 0,00 € = 108,00 €`. Likučiai sumažėja po 1.
3. Vėl pasirinkti tuos 3 žaidimus, įvesti `ZAIDIMAI15`: `120,00 € − 18,00 € = 102,00 €` (nepridedama 10 %).
4. Peržiūrėti krepšelį su žaidimu `4` (PEGI 18), pirkėju `102`: parodoma klaida `AGE_RESTRICTED`.
5. Su pirkėju `101` pabandyti užsakyti `4` žaidimo **2 vnt.**, nors yra 1: `INSUFFICIENT_STOCK`; likutis lieka 1.
6. Pakeisti parduotuvę į **Kaunas**: matomi tik Kauno žaidimai, pirkėjai ir užsakymai. Naršyklėje išbandyti `http://localhost:8080/api/tenants/2/orders/1` (jei užsakymas Nr. 1 sukurtas Vilniuje): HTTP 404.
7. Terminale vykdyti `mvn test` ir parodyti testų rezultatus.

**Pastaba:** demo 4 veiksme ranka galima parinkti 1 vnt. `Resident Evil Village`; demo 5 veiksme to paties žaidimo kiekį nustatyti `2`.

## API pavyzdys

```http
POST /api/tenants/1/orders
Content-Type: application/json

{
  "buyerId": 101,
  "items": [
    {"gameId": 1, "condition": "NEW", "quantity": 1},
    {"gameId": 2, "condition": "NEW", "quantity": 1},
    {"gameId": 3, "condition": "NEW", "quantity": 1}
  ],
  "discountCode": "ZAIDIMAI15",
  "voucherCode": null,
  "deliveryMethod": "COURIER"
}
```

Papildomi endpointai:

- `GET /api/tenants/{tenant}/games`
- `GET /api/tenants/{tenant}/buyers`
- `GET /api/tenants/{tenant}/orders`
- `GET /api/tenants/{tenant}/orders/{id}`

Klaidų atveju siunčiamas HTTP 400/404/409 ir JSON `{"code":"...","message":"..."}`.

## Kodas ir atsakomybės

- `api/` – HTTP užklausos, klaidų pranešimai.
- `service/OrderService` – taisyklės, tenant patikros, vientisa transakcija.
- `service/PricingService` ir `DiscountRule` implementacijos – kainodara (Strategy).
- `storage/GameRepository` – tik tenant kontekste vykdomos DB užklausos; serverio logika neleidžia pasiekti kitos parduotuvės įrašų.
- `storage/DemoData` – dviejų parduotuvių pradiniai duomenys.
- `src/test/` – JUnit 5 / Spring Boot testai.
- `static/index.html` – nedidelė naudotojo sąsaja.

## PostgreSQL pasirinktinai

Sukurti PostgreSQL duomenų bazę `gameshelf` ir naudotoją su teise kurti lenteles. Nustatyti aplinkos kintamuosius `DB_URL`, `DB_USER`, `DB_PASSWORD` ir paleisti:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Pavyzdžiui, `DB_URL=jdbc:postgresql://localhost:5432/gameshelf`. Tikrų slaptažodžių į Git nekelti.

## GitHub pateikimas

Naudoti **tą pačią I užduoties GitHub repozitoriją**, visus projekto failus (`pom.xml`, `src/`, `README.md`, `.gitignore`) įkelti iki atsiskaitymo:

```bash
git add .
git commit -m "II dalis: veikiantis GameShelf prototipas ir testai"
git push
```

## II ir III etapo ribos

Šiame etape įdėta paprasta naudotojo sąsaja, veikiantis užsakymo scenarijus, testai ir tenant atskyrimas. Sąmoningai neįdiegta autentifikacija, rolės, realūs mokėjimai, konteinerizavimas bei 20 gijų / 50 kartų kartojamas konkurencijos kokybės atributas – pastarasis pirmojo dokumento plane numatytas tolesniam etapui, o II reikalavimų PDF jo dar nereikalauja. I etape numatytą JPA šiame minimaliame prototipe pakeičia `JdbcTemplate`, išlaikant Spring Boot, transakcijas ir suderinamumą su PostgreSQL.

**Prieš pateikimą:** dėstytojo reikalavimu I užduotis turi būti patvirtinta. Atsiskaitymo metu privaloma gebėti paaiškinti kodą.


## 2026-11-16 pataisymas

- `GameRepository.createOrder` dabar nurodo tik `ID` generuojamą stulpelį, kad H2 negrąžintų kelių sugeneruotų laukų, dėl kurių `GeneratedKeyHolder.getKey()` gali mesti išimtį.
- Puslapis tiksliau parodo serverio HTTP klaidą, jei atsakas nėra JSON.
- Po failų pakeitimo sustabdykite serverį `Ctrl+C`, tada paleiskite `mvn spring-boot:run` ir iš naujo atverkite puslapį `Ctrl+F5`.
