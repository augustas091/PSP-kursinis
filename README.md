# GameShelf III

GameShelf – Java 21 ir Spring Boot programa, skirta kelių žaidimų parduotuvių katalogui bei užsakymams valdyti. Sistema pateikia žaidimų katalogą, pirkėjų sąrašą, krepšelį ir užsakymų istoriją. Ji tikrina likučius bei PEGI amžiaus ribojimus, apskaičiuoja nuolaidas, dovanų čekius ir pristatymą, o užsakymą įrašo duomenų bazės transakcijoje.

## Galimybės

- Kelių parduotuvių duomenų izoliacija ir prisijungimas pagal vaidmenį (`ADMIN`, `STAFF`).
- Žaidimų katalogas, pirkėjai, atsargų kiekiai ir užsakymų istorija.
- PEGI tikrinimas ir apsauga nuo atsargų pardavimo žemiau nulio, įskaitant vienalaikius užsakymus.
- 10 % komplekto nuolaida arba 15 % nuolaida naujiems žaidimams su kodu `ZAIDIMAI15`; pritaikoma palankesnė procentinė nuolaida.
- Dovanų čekis taikomas po procentinės nuolaidos. Nuolaidos kodas ir čekis yra neprivalomi.
- Kurjerio pristatymas kainuoja 3,99 €, kai suma po nuolaidų yra mažesnė už parduotuvės nemokamo pristatymo ribą. Parduotuvės administratorius gali keisti tik savo parduotuvės ribą.
- REST API apsaugota HTTP Basic autentifikacija ir tikrinama prieiga prie konkrečios parduotuvės.
- Docker Compose paleidžia programą ir PostgreSQL duomenų bazę.

## Reikalavimai

### Paleidimas su Docker

- Docker Desktop (Windows aplinkoje turi veikti Docker Engine / WSL 2).
- Docker Compose v2 (`docker compose` komanda).

### Paleidimas ir testai be Docker

- JDK 21.
- Maven 3.9 arba naujesnis.

## Paleidimas su Docker Compose

1. Nukopijuok `.env.example` į `.env`:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Atidaryk `.env` ir pakeisk `change-this-...` reikšmes savo slaptažodžiais. Kiekvienas nustatymas turi būti atskiroje eilutėje, be papildomų pasvirųjų brūkšnių. `.env` faile laikyk tik vietinius slaptažodžius – jo nekelk į GitHub.
3. Iš projekto šakninio aplanko paleisk:

   ```powershell
   docker compose up --build -d
   ```

4. Atidaryk [http://localhost:8080](http://localhost:8080).

Patikrinti konteinerių būseną:

```powershell
docker compose ps
```

Peržiūrėti programos žurnalus:

```powershell
docker compose logs --tail 100 app
```

Sustabdyti paslaugas nepašalinant duomenų bazės duomenų:

```powershell
docker compose down
```

Duomenų bazė saugoma Docker tome. `docker compose down -v` pašalina ir šį tomą, todėl ištrina vietinius duomenų bazės duomenis.

## Demonstracinės paskyros

| Naudotojo vardas | Parduotuvė | Vaidmuo | Slaptažodis nustatomas `.env` kintamuoju |
|---|---|---|---|
| `vilnius-admin` | Vilnius | `ADMIN` | `GAMESHELF_VILNIUS_ADMIN_PASSWORD` |
| `vilnius-staff` | Vilnius | `STAFF` | `GAMESHELF_VILNIUS_STAFF_PASSWORD` |
| `kaunas-admin` | Kaunas | `ADMIN` | `GAMESHELF_KAUNAS_ADMIN_PASSWORD` |

Paskyros sukuriamos pirmą kartą inicijuojant duomenų bazę. Pakeitus slaptažodžius `.env` faile, jau sukurtų paskyrų slaptažodžiai automatiškai nepasikeičia. Vietinei demonstracijai iš naujo sukurti galima pašalinus DB tomą (`docker compose down -v`) ir paleidus Compose iš naujo; taip ištrinami visi tame tome saugoti duomenys.

## Vietinis paleidimas be Docker

Iš projekto aplanko paleisk:

```powershell
mvn spring-boot:run
```

Programa naudoja vietinę H2 duomenų bazę aplanke `data/` ir pasiekiama adresu [http://localhost:8080](http://localhost:8080). Jei paskyros nebuvo pakeistos aplinkos kintamaisiais, naudojami demonstraciniai prisijungimai:

| Naudotojo vardas | Slaptažodis |
|---|---|
| `vilnius-admin` | `dev-vilnius-admin` |
| `vilnius-staff` | `dev-vilnius-staff` |
| `kaunas-admin` | `dev-kaunas-admin` |

## Testai

Paleisti visus automatinius testus:

```powershell
mvn test
```

Testai apima užsakymų kainodarą, neprivalomus nuolaidos ir čekio kodus, amžiaus bei likučio tikrinimą, parduotuvių prieigos izoliaciją ir vienalaikius pirkimo bandymus. Testų ataskaitos generuojamos `target/surefire-reports/` aplanke. Papildomas architektūros aprašymas ir bandymų santrauka pateikiami `docs/` aplanke.

## Projekto struktūra

```text
src/main/java/lt/gameshelf/   Java programa (API, konfigūracija, domenas, paslaugos ir saugykla)
src/main/resources/            DB schema, Spring konfigūracija ir žiniatinklio sąsaja
src/test/java/lt/gameshelf/   Automatizuoti testai
docs/                          Architektūros ir testavimo dokumentai
Dockerfile                     Programos konteinerio kūrimas
docker-compose.yml             Programos ir PostgreSQL paleidimas
.env.example                   Vietinės aplinkos kintamųjų šablonas
```

## API santrauka

API užklausoms būtina prisijungti su konkrečios parduotuvės naudotoju. Pagrindiniai keliai:

| Metodas ir kelias | Veiksmas |
|---|---|
| `GET /api/session` | Prisijungusio naudotojo parduotuvė ir vaidmuo. |
| `GET /api/tenants/{id}/games` | Parduotuvės katalogas ir likučiai. |
| `GET /api/tenants/{id}/buyers` | Parduotuvės pirkėjai. |
| `GET /api/tenants/{id}/orders` | Parduotuvės užsakymų sąrašas. |
| `GET /api/tenants/{id}/orders/{orderId}` | Užsakymo duomenys ir eilutės. |
| `GET /api/tenants/{id}/settings` | Parduotuvės nustatymai. |
| `PUT /api/tenants/{id}/settings` | Administratoriaus parduotuvės pavadinimo ir nemokamo pristatymo ribos atnaujinimas. |
| `POST /api/tenants/{id}/orders` | Užsakymo pateikimas. |

## GitHub įkėlimas

Į GitHub įkelk projekto failus, įskaitant `.env.example`, bet ne `.env`, `target/` ar `data/`. Šios išimtys jau įrašytos į `.gitignore`. Prieš viešindamas repozitoriją patikrink, kad `.env` nebūtų įkeltas ir slaptažodžiai nebūtų įrašyti į kitus failus.

## Dokumentacija

- [Architektūros dokumentas](docs/III-architekturos-dokumentas.md)
- [Testų rezultatų santrauka](docs/test-results.md)
