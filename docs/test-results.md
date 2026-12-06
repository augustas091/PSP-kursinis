# III etapo testų rezultatai

Paleidimo data: 2026-12-06. Komanda: `mvn test`.

| Testų klasė | Paskirtis | Testų skaičius | Nepavyko | Klaidos | Praleista |
|---|---|---:|---:|---:|---:|
| `OrderConcurrencyTest` | 20 vienalaikių pirkimų × 50 kartojimų; kiekviename rate 5 vienodos paskutinės kopijos | 1 (9,821 s) | 0 | 0 | 0 |
| `OrderServiceTest` | Kainodara, PEGI, čekiai, likučiai, tenant apribojimai ir tenant pristatymo slenksčio poveikis | 10 (1,610 s) | 0 | 0 | 0 |
| `TenantSecurityTest` | 401 autentifikacija, 403 tarp tenantų, ADMIN/STAFF teisės, nustatymų izoliacija ir užsakymas be kodų | 4 (3,219 s) | 0 | 0 | 0 |
| **Iš viso** |  | **15** | **0** | **0** | **0** |

Maven rezultatas: `BUILD SUCCESS`. Konkurencijos teste visuose 50 ratų pavyko po 5 užsakymus, 15 bandymų atmesta dėl nepakankamo likučio, galutinis likutis buvo 0, o užsakymo eilučių kiekis – 5. Tenant kainodaros testas pakeitė Vilniaus nemokamo pristatymo slenkstį į 20,00 €: 25,00 € užsakymui Vilniuje pristatymas buvo 0,00 €, o Kaune liko 3,99 € pagal 50,00 € slenkstį. API testas patvirtino, kad užsakymas be nuolaidos ir čekio kodo priimamas. Testų duomenų bazė – H2 PostgreSQL suderinamumo režimu. Visus bandymus galima pakartoti projekto šakniniame aplanke vykdant `mvn test`; detali Maven suvestinė po vykdymo atsiranda `target/surefire-reports/` aplanke.

Compose paleidimas naudoja PostgreSQL konteinerį. Automatinė Maven suvestinė yra iš H2 suderinamumo režimo; PostgreSQL specifinis integracinis konkurencijos testas į šią suvestinę neįtrauktas.
