package ua.edu.ldubgd.support.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ua.edu.ldubgd.support.config.SecurityConfiguration;
import ua.edu.ldubgd.support.dto.RequestDtos.Create;
import ua.edu.ldubgd.support.dto.RequestDtos.Item;
import ua.edu.ldubgd.support.dto.RequestDtos.ItemInput;
import ua.edu.ldubgd.support.service.AccountService;
import ua.edu.ldubgd.support.service.CatalogService;
import ua.edu.ldubgd.support.service.RequestService;
import ua.edu.ldubgd.support.service.SupportException;

@WebMvcTest({RequestApi.class, CatalogApi.class})
@Import(SecurityConfiguration.class)
class RequestApiTest {
    @Autowired MockMvc mvc;
    @MockitoBean RequestService requests;
    @MockitoBean CatalogService catalog;
    @MockitoBean AccountService accounts;

    @Test
    void returnsProblemDetailsAndBasicChallengeForAnAnonymousCall() throws Exception {
        mvc.perform(get("/api/requests"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Basic")))
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void alsoReturnsProblemDetailsForAnInvalidBasicLogin() throws Exception {
        when(accounts.loadUserByUsername("someone")).thenThrow(new UsernameNotFoundException("Missing"));
        mvc.perform(get("/api/requests").with(httpBasic("someone", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser(username = "volunteer", roles = "VOLUNTEER")
    void rejectsCatalogWritesByVolunteersBeforeCallingTheService() throws Exception {
        mvc.perform(post("/api/catalog/items").contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"Плед","categoryId":1,"unit":"шт."}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(catalog);
    }

    @Test
    @WithMockUser(username = "family", roles = "FAMILY")
    void suppliesLocationAfterCreatingARequest() throws Exception {
        when(requests.create("family", new Create("Потрібен плед", "Для дому", 1L, 2))).thenReturn(8L);
        mvc.perform(post("/api/requests").contentType(APPLICATION_JSON).content("""
                        {"title":"Потрібен плед","description":"Для дому","itemId":1,"quantity":2}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/requests/8"));
    }

    @Test
    @WithMockUser(username = "family", roles = "FAMILY")
    void reportsFieldValidationAsProblemDetails() throws Exception {
        mvc.perform(post("/api/requests").contentType(APPLICATION_JSON).content("""
                        {"title":"","description":"Для дому","itemId":1,"quantity":0}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[*].field", hasItem("title")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("quantity")));
        verifyNoInteractions(requests);
    }

    @Test
    @WithMockUser(username = "family", roles = "FAMILY")
    void returnsNotFoundForAHiddenOrMissingRequest() throws Exception {
        when(requests.get("family", 99L)).thenThrow(SupportException.missing("Заявку не знайдено."));
        mvc.perform(get("/api/requests/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Заявку не знайдено."));
    }

    @Test
    @WithMockUser(username = "family", roles = "FAMILY")
    void createsANestedPositionUnderItsParentRequest() throws Exception {
        when(requests.addItem("family", 3L, new ItemInput(1L, 2)))
                .thenReturn(new Item(9L, 1L, "Плед", "шт.", 2));
        mvc.perform(post("/api/requests/3/items").contentType(APPLICATION_JSON)
                        .content("{\"itemId\":1,\"quantity\":2}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/requests/3/items/9"))
                .andExpect(jsonPath("$.name").value("Плед"));
    }

    @Test
    @WithMockUser(username = "volunteer", roles = "VOLUNTEER")
    void mapsAConcurrentClaimConflictToHttp409() throws Exception {
        doThrow(SupportException.conflict("Заявку вже взято.")).when(requests).claim("volunteer", 8L);
        mvc.perform(put("/api/requests/8/assignment"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @WithMockUser(username = "family", roles = "FAMILY")
    void retainsCsrfProtectionForWebForms() throws Exception {
        mvc.perform(post("/logout")).andExpect(status().isForbidden());
    }
}
