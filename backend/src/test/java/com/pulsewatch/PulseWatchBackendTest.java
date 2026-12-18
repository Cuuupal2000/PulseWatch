package com.pulsewatch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:pulsewatchtest;DB_CLOSE_DELAY=-1",
        "pulsewatch.check-interval-ms=600000"
})
class PulseWatchBackendTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicStatusEndpointAndSeededMonitorsLoadCleanly() throws Exception {
        mockMvc.perform(get("/api/v1/monitors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4));

        mockMvc.perform(get("/api/v1/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMonitors").value(4))
                .andExpect(jsonPath("$.overallStatus").isNotEmpty());
    }
}
