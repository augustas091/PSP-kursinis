package lt.gameshelf.storage;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DemoData implements CommandLineRunner {
    private final JdbcTemplate db;
    private final PasswordEncoder passwords;
    private final Environment env;

    public DemoData(JdbcTemplate db, PasswordEncoder passwords, Environment env) {
        this.db = db;
        this.passwords = passwords;
        this.env = env;
    }

    @Override
    public void run(String... args) {
        Integer tenants = db.queryForObject("SELECT COUNT(*) FROM tenants", Integer.class);
        if (tenants == null || tenants == 0) {
            db.update("INSERT INTO tenants(id,name) VALUES (1,'GameShelf Vilnius'),(2,'GameShelf Kaunas')");
            db.update("INSERT INTO buyers(id,tenant_id,name,birth_date) VALUES (101,1,'Suaugęs pirkėjas',DATE '2000-01-01'),(102,1,'Nepilnametis pirkėjas',DATE '2010-12-20'),(201,2,'Kitos parduotuvės pirkėjas',DATE '1999-01-01')");
            db.update("INSERT INTO games(id,tenant_id,title,platform,game_condition,pegi,price,stock) VALUES (1,1,'Astro Bot','PS5','NEW',7,60.00,5),(2,1,'Gran Turismo 7','PS5','NEW',3,40.00,5),(3,1,'Sackboy','PS5','NEW',7,20.00,5),(4,1,'Resident Evil Village','PS5','USED',18,25.00,1),(5,1,'Žaidimas už 50 €','SWITCH','NEW',3,50.00,3),(6,1,'Žaidimas už 49,99 €','SWITCH','NEW',3,49.99,3),(21,2,'Zelda','SWITCH','NEW',12,59.99,4),(22,2,'Mario Kart','SWITCH','USED',3,25.00,2)");
            db.update("INSERT INTO vouchers(id,tenant_id,code,amount,redeemed) VALUES (1,1,'DOVANA30',30.00,FALSE),(2,1,'DOVANA150',150.00,FALSE),(3,2,'KAUNAS20',20.00,FALSE)");
        }
        addUser("vilnius-admin", "GAMESHELF_VILNIUS_ADMIN_PASSWORD", "dev-vilnius-admin", 1, "ADMIN");
        addUser("vilnius-staff", "GAMESHELF_VILNIUS_STAFF_PASSWORD", "dev-vilnius-staff", 1, "STAFF");
        addUser("kaunas-admin", "GAMESHELF_KAUNAS_ADMIN_PASSWORD", "dev-kaunas-admin", 2, "ADMIN");
    }

    private void addUser(String username, String variable, String fallback, long tenant, String role) {
        Integer count = db.queryForObject("SELECT COUNT(*) FROM store_users WHERE username=?", Integer.class, username);
        if (count == null || count == 0) {
            String password = env.getProperty(variable, fallback);
            db.update("INSERT INTO store_users(username,password_hash,tenant_id,role) VALUES (?,?,?,?)",
                username, passwords.encode(password), tenant, role);
        }
    }
}
