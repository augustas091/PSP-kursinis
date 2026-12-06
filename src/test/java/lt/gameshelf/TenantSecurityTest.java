package lt.gameshelf;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:gameshelf-security;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class TenantSecurityTest {
    @Autowired MockMvc mvc;

    @Test
    void protectedApiRequiresLogin() throws Exception {
        mvc.perform(get("/api/tenants/1/games")).andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }

    @Test
    void orderWithoutDiscountOrVoucherCodesSucceeds() throws Exception {
        mvc.perform(post("/api/tenants/1/orders")
                .with(httpBasic("vilnius-staff", "dev-vilnius-staff"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"buyerId\":101,\"items\":[{\"gameId\":2,\"condition\":\"NEW\",\"quantity\":2}],\"discountCode\":null,\"voucherCode\":null,\"deliveryMethod\":\"COURIER\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.discount").value(0.0))
            .andExpect(jsonPath("$.shipping").value(0.0))
            .andExpect(jsonPath("$.total").value(80.0));
    }

    @Test
    void userCanReadOwnTenantButCannotReadAnother() throws Exception {
        mvc.perform(get("/api/tenants/1/games").with(httpBasic("vilnius-staff", "dev-vilnius-staff")))
            .andExpect(status().isOk());
        mvc.perform(get("/api/tenants/2/games").with(httpBasic("vilnius-staff", "dev-vilnius-staff")))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("TENANT_FORBIDDEN"));
    }

    @Test
    void onlyTenantAdminCanChangeSettingsAndChangeIsTenantScoped() throws Exception {
        mvc.perform(put("/api/tenants/1/settings")
                .with(httpBasic("vilnius-staff", "dev-vilnius-staff"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Neturėtų pasikeisti\",\"freeShippingThreshold\":20.00}"))
            .andExpect(status().isForbidden());

        mvc.perform(put("/api/tenants/1/settings")
                .with(httpBasic("vilnius-admin", "dev-vilnius-admin"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Vilniaus žaidimų centras\",\"freeShippingThreshold\":20.00}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Vilniaus žaidimų centras"))
            .andExpect(jsonPath("$.freeShippingThreshold").value(20.00));

        mvc.perform(get("/api/tenants/1/settings").with(httpBasic("vilnius-staff", "dev-vilnius-staff")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Vilniaus žaidimų centras"))
            .andExpect(jsonPath("$.freeShippingThreshold").value(20.00));
        mvc.perform(get("/api/tenants/2/settings").with(httpBasic("kaunas-admin", "dev-kaunas-admin")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("GameShelf Kaunas"))
            .andExpect(jsonPath("$.freeShippingThreshold").value(50.00));

        mvc.perform(put("/api/tenants/1/settings")
                .with(httpBasic("vilnius-admin", "dev-vilnius-admin"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"GameShelf Vilnius\",\"freeShippingThreshold\":50.00}"))
            .andExpect(status().isOk());
    }
}
