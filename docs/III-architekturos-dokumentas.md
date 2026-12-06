# GameShelf III etapo architektūros dokumentas

## Projektas

„GameShelf“ yra kelioms fizinių kompiuterinių žaidimų parduotuvėms skirta užsakymų sistema. Prisijungęs darbuotojas parenka pirkėją ir prekes, pritaiko nuolaidos ar čekio kodą ir pateikia užsakymą. Sistema tikrina kliento prieigą, PEGI ribą ir likutį, apskaičiuoja kainą bei vienoje transakcijoje patvirtina užsakymą. Parduotuvės administratorius gali pakeisti savo parduotuvės nemokamo pristatymo slenkstį, kuris keičia užsakymo kainą.

## Projektavimas galutinėje sistemoje

### Naudotojo veiksmas

Vilniaus darbuotojas prisijungia, parenka pirkėją ir žaidimus, tada pateikia užsakymą. Serveris patikrina, kad naudotojas priklauso Vilniaus parduotuvei, kad pirkėjas atitinka žaidimo PEGI ribą ir kad prekių likutis pakankamas. `PricingService` apskaičiuoja geriausią procentinę nuolaidą, po jos pritaiko čekį ir pristatymą. Jei visos patikros sėkmingos, `OrderService` vienoje DB transakcijoje sumažina likutį ir įrašo užsakymą; kitu atveju grąžina klaidos kodą.

### Sistemos schema ir duomenų kelias

```text
Darbuotojas / administratorius
     │ prisijungimas ir užsakymo įvestis
     ▼
Statinis HTML klientas ── HTTP Basic ── Spring Security
     │                                      │ store_users, BCrypt, rolė
     │                                      ▼
     └── API užklausa ── GameController ── TenantAccessService
                              │ tenant ID, pirkėjas, krepšelis, kodai, nustatymas
                              ▼
                       OrderService (@Transactional)
                         ├── PricingService ── DiscountRule strategijos + tenant slenkstis
                         └── GameRepository (JdbcTemplate, tenant SQL)
                                      │ UPDATE ... WHERE stock >= ?
                                      ▼
                            PostgreSQL konteineris
                               Docker tūris
```

| Komponentas | Atsakomybė šiame scenarijuje | Vieta galutiniame kode |
|---|---|---|
| Prisijungimas ir rolės | Tikrina HTTP Basic slaptažodį; iš naudotojo įrašo nustato tenantą ir rolę. | `src/main/java/lt/gameshelf/config/SecurityConfig.java`; `storage/DemoData.java`; `src/main/resources/schema.sql` |
| Tenant prieigos patikra | Pagal autentifikuoto naudotojo DB tenant ID leidžia skaityti tik jo parduotuvės duomenis. | `src/main/java/lt/gameshelf/service/TenantAccessService.java` |
| Kliento nustatymai | `ADMIN` keičia tik savo parduotuvės nemokamo pristatymo slenkstį; jis naudojamas skaičiuojant užsakymo pristatymo kainą. | `api/GameController.java`; `storage/GameRepository.java`; `service/PricingService.java` |
| Užsakymo API | Priima užsakymo įvestį ir perduoda ją verslo logikai. | `src/main/java/lt/gameshelf/api/GameController.java` |
| Užsakymo procesas | Tikrina pirkėją, PEGI, kiekius, kainą; vienoje DB transakcijoje nurašo likučius ir saugo užsakymą. | `src/main/java/lt/gameshelf/service/OrderService.java`, `checkout(...)` |
| Kainodara | Apskaičiuoja nuolaidą, čekį ir pristatymą. | `src/main/java/lt/gameshelf/service/PricingService.java`; `BundleDiscount.java`; `NewGamesDiscount.java` |
| Duomenų saugykla | Vykdo tenant apribotas SQL užklausas ir sąlyginį likučio nurašymą. | `src/main/java/lt/gameshelf/storage/GameRepository.java` |
| Konteineriai | Kartu paleidžia Spring Boot programą ir PostgreSQL; perduoda nustatymus aplinkos kintamaisiais. | `Dockerfile`; `docker-compose.yml`; `.env.example` |

### Pasirinkimas ir jo pagrindimas

Kainodarai naudojamas `DiscountRule` strategijų sąrašas, kurį `PricingService` gauna per priklausomybių injekciją. Kiekviena taisyklė turi atskirą klasę. Naują taisyklę galima pridėti nekeičiant `OrderService` užsakymo transakcijos ir esamų nuolaidų klasių; taip sumažinama rizika netyčia pakeisti jau veikiančią kainodarą.

Likutis nurašomas sąlyginiu SQL `UPDATE ... WHERE stock >= ?`, o visą užsakymo kūrimą gaubia `@Transactional`. Sąlyginis atnaujinimas tikrina ir pakeičia likutį vienu DB veiksmu, todėl du vienalaikiai pirkėjai negali abu nurašyti tos pačios paskutinės kopijos. DB `CHECK (stock >= 0)` yra papildoma apsauga.

### Nedidelis pakeitimas ir testas

Pridėjus taisyklę „penktas naudotos prekės vienetas kainuoja 20 % mažiau“, sukurčiau naują `DiscountRule` realizaciją ir jos vienetinį testą. Testo įvestis: viena naudota prekė po 20,00 €, kiekis 5, be kupono ir pristatymo. Laukiamas naujos taisyklės rezultatas – 4,00 € nuolaida penktam vienetui; senos kainodaros testai turi likti nepakeisti ir praeiti. Šis pakeitimas nepaliestų `OrderService` transakcijos.

Per gynimą galima parodyti `OrderService.checkout(...)`, `PricingService.calculate(...)` ir `GameRepository.takeStock(...)`, taip pat atitinkamus `OrderServiceTest` bei `OrderConcurrencyTest` testus.

## Pagrindinis kokybės atributas

**Atributas:** duomenų nuoseklumas ir patikimumas vienu metu pateikiant užsakymus. Jis svarbus, nes fizinių žaidimų likutis dažnai yra mažas, o perpardavus tą pačią kopiją keliems pirkėjams užsakymo įvykdyti nepavyktų.

**Pradinis tikslas:** [I etapo projektavimo dokumentas, 4 skyriaus „Kokybės atributas“](PSP-I-etapo-projektavimo-dokumentas.pdf#page=3) nustato 20 vienalaikių pirkimo bandymų, 5 pradines kopijas ir 50 pakartojimų. Kiekviename rate turi pavykti tiksliai 5 užsakymai, atmesti 15, galutinis likutis turi būti 0, užsakymo eilučių kiekis – 5, o likutis neturi tapti neigiamas.

**Sprendimas kode:** `OrderService.checkout(...)` vykdo vieną transakciją; `GameRepository.takeStock(...)` mažina likutį sąlyginiu atominiu atnaujinimu. Testas `src/test/java/lt/gameshelf/OrderConcurrencyTest.java` prieš kiekvieną iš 50 ratų nustato 5 kopijas, vienu metu paleidžia 20 klientų ir tikrina visas pradines sąlygas bei rezultatus.

| Sėkmės kriterijus | Faktinis rezultatas | Išvada ir įrodymas |
|---|---|---|
| Kiekviename iš 50 ratų: 5 užsakymai pavyksta, 15 atmetami dėl likučio, likutis 0, užsakymų eilučių kiekis 5. | 50 ratų: kiekviename 5 užsakymai pavyko, 15 atmesti, likutis 0 ir užsakymo eilučių kiekis 5; iš viso `mvn test` pateikė 15 testų, 0 klaidų ir `BUILD SUCCESS`. | Rezultatas pasiekė visus pradinio plano skaitinius tikslus. Pakartojimo komanda ir testų suvestinė pateiktos `README.md` bei `docs/test-results.md`. Bandymo DB yra H2 PostgreSQL suderinamumo režimu; Compose PostgreSQL specifinis integracinis testas į šią suvestinę neįtrauktas. |

Kiti `OrderServiceTest` atvejai tikrina kainodarą, PEGI ribą, kuponą, likučius, tenant apribojimus ir transakcijas. `TenantSecurityTest` tikrina neprisijungusio naudotojo 401, kito tenant 403, `STAFF` ir `ADMIN` teises.

## SaaS veikimas ir paleidimas

### Prisijungimas ir klientų izoliacija

Naudotojas yra susietas su vienu tenant įrašu `store_users` lentelėje. `TenantAccessService` prieš API veiksmą patikrina autentifikuoto naudotojo tenant ID; pakeitus URL tenant ID, prieiga nepasikeičia. `TenantSecurityTest` parodo, kad Vilniaus paskyra Kauno duomenų užklausai gauna 403 `TENANT_FORBIDDEN`.

### Rolės ir kliento konfigūracija

`ADMIN` per `PUT /api/tenants/{id}/settings` gali keisti savo parduotuvės nemokamo pristatymo slenkstį; `STAFF` tą patį veiksmą gauna 403 `ROLE_FORBIDDEN`. `TenantSecurityTest` patikrina rolę ir tai, kad Vilniaus slenksčio pakeitimas nekeičia Kauno nustatymo. Elgesio testas pateikia po 25,00 € užsakymą iš abiejų parduotuvių: Vilniuje su 20,00 € slenksčiu pristatymas nemokamas, Kaune su 50,00 € slenksčiu kainuoja 3,99 €. Tai įrodo, kad nustatymas keičia užsakymo rezultatą tik vienam klientui.

### API užklausa

API naudoja `SessionCreationPolicy.STATELESS`. Kiekvienoje užklausoje HTTP Basic kredencialai pateikiami `Authorization` antraštėje, o tenant ir rolė nuskaitomi pagal naudotojo DB įrašą. Todėl kitam serverio procesui nereikalinga ankstesnės užklausos būsena atmintyje.

### Vietinis paleidimas ir konfigūracija

Po pradinio `.env.example` nukopijavimo į `.env` ir slaptažodžių nustatymo, projekto šakniniame aplanke paleidžiama viena komanda:

```powershell
docker compose up --build -d
```

`docker-compose.yml` perduoda `DB_USER`, `DB_PASSWORD` ir demo paskyrų slaptažodžius programos bei DB konteineriams. PostgreSQL duomenys saugomi Docker tūryje. Išsamūs žingsniai, sveikatos patikra ir API demonstracija pateikti `README.md`. Paleidus komandą vartotojo kompiuteryje, parodytas Compose rezultatas: DB būsena `Healthy`, programos konteineris `Started`.

## Kas pasikeitė nuo I etapo ir kodėl

Pradinis planas pateikiamas [I etapo projektavimo dokumente](PSP-I-etapo-projektavimo-dokumentas.pdf). Jame numatyta `Thymeleaf`, Spring Data JPA, PostgreSQL, Testcontainers ir optimistinis užrakinimas `@Version`.

| I etapo planas | Galutinis sprendimas | Pakeitimo priežastis ir pasekmė |
|---|---|---|
| `Thymeleaf` sąsaja | Statinis HTML failas, įtrauktas į Spring Boot resursus | Sąsaja ir API pateikiamos vienu vykdomu programos artefaktu; nereikia atskiro sąsajos surinkimo žingsnio. |
| Spring Data JPA | `JdbcTemplate` ir aiškios tenant apribotos SQL užklausos | Tiesioginis SQL leidžia aiškiai matyti tenant filtrą ir sąlyginį atominį likučio nurašymą. Už tai tenka daugiau SQL ir DB žemėlapiavimo rašyti rankiniu būdu. |
| PostgreSQL ir Testcontainers | PostgreSQL naudojama Compose paleidime; automatiniai testai vykdomi H2 PostgreSQL suderinamumo režimu | H2 leidžia greitai ir pakartojamai vykdyti 50 konkurencijos bandymo ratų be atskiro konteinerio. Tai neįrodo visų PostgreSQL specifinių savybių, todėl realus Compose paleidimas atskirai parodomas. |
| `@Version` ir ribotas pakartojimas | Sąlyginis `UPDATE ... WHERE stock >= ?` kartu su `@Transactional` ir DB `CHECK` apribojimu | Likučio sąlyga patikrinama ir atnaujinama vienu SQL veiksmu, todėl nebereikia programinio konflikto pakartojimo. 50 × 20 bandymas tikrina, kad pradinis 5 kopijų tikslas pasiekiamas. |
| 20 klientų, 5 kopijos, 50 ratų | Tas pats bandymo scenarijus ir tie patys sėkmės skaičiai | Įgyvendinimas sutapatintas su I etapo sėkmės kriterijumi; faktiniai skaičiai pateikti `docs/test-results.md`. |
| Vienas sistemos nemokamo pristatymo slenkstis – 50,00 € | Kiekvienas tenant turi atskirą `free_shipping_threshold`; API leidžia keisti tik ADMIN | SaaS klientas gali pritaikyti pristatymo kainodarą savo parduotuvei. Testas parodo, kad Vilniaus slenksčio pakeitimas nekeičia Kauno nustatymo ar užsakymo kainos. |

II etape jau veikė pagrindinis užsakymo modulis. III etape pridėti autentifikavimas, `ADMIN` ir `STAFF` rolės, klientų izoliacija, parduotuvės nustatymai ir konteinerizuotas PostgreSQL paleidimas.

## AI panaudojimas

| Įrankis ir užduotis | Kas panaudota | Kas atmesta ar perrašyta ir kodėl | Kaip patikrinta |
|---|---|---|---|
| Claude, I etapo projektavimo dokumentas | Pradinio dokumento klaidų tikrinimas, nuolaidų ir testų scenarijų pasiūlymai, minčių perfrazavimas. I etapo dokumente nurodyta, kad pasiūlymai panaudoti. | Pirminis tekstas buvo peržiūrėtas ir sutikrintas su užduoties reikalavimais; I etapo dokumente nepanaudotų pasiūlymų nenurodyta. | I etapo dokumento autorius nurodo perskaitęs dokumentą ir sutikrinęs kiekvieną taisyklę su užduoties aprašu. |
| Codex, III etapo kodas ir dokumentai | Pagalba kuriant autentifikavimo, tenant teisių, konteinerių, testų ir dokumentacijos sprendimų juodraščius bei derinant paleidimą. | Pasiūlymai pritaikyti esamai projekto struktūrai ir užduoties pradiniam planui; klaidingos prisijungimo vardų prielaidos patikrintos kode ir pataisytos. AI nėra sistemos vykdymo metu naudojama funkcija. | `mvn test` patikrina verslo, prieigos ir konkurencijos atvejus. Compose buvo paleistas vartotojo kompiuteryje; išvestyje DB rodoma `Healthy`, programa – `Started`. |

## Papildomų balų galimybės

Už mobiliosios programos, debesijos diegimo ir AI pagrįstos sistemos funkcijos balų nepretenduojama. I etape planuotas palaikomumo bandymas (naujos nuolaidų taisyklės pridėjimas nekeičiant esamų klasių ir visų senų testų išsaugojimas) kaip atskiras, pakartojamas pakeitimų palyginimas dar nepateiktas, todėl už antrą kokybės atributą balų nepretenduojama.


