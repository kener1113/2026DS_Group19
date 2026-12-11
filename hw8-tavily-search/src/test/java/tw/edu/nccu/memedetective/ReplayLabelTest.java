package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** 離線重播不可冒充即時搜尋：頁面與開機動畫都不能寫「已連線」或 ONLINE。 */
@SpringBootTest(properties = {"demo.mode=replay", "demo.dir=target/replay-label-test"})
class ReplayLabelTest {
    @Autowired
    private WebApplicationContext context;

    @Test
    void replayPagesSayReplayAndNeverClaimALiveConnection() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        for (String path : new String[] {"/", "/images", "/pages", "/sites"}) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().string(containsString("離線重播模式")))
                    .andExpect(content().string(containsString("離線重播模式：顯示預先錄製結果，未連線 Tavily")))
                    .andExpect(content().string(containsString("data-api-state=\"REPLAY\"")))
                    .andExpect(content().string(not(containsString("Tavily API 已連線就緒"))));
        }
        mvc.perform(get("/api/status")).andExpect(content().string(containsString("\"state\":\"REPLAY\"")));
    }

    @Test
    void bootAnimationOnlyShowsOnlineForALiveConnection() throws Exception {
        String js = Files.readString(Path.of("src/main/resources/static/cosmic.js"), StandardCharsets.UTF_8);
        assertTrue(js.contains("const live = String(labelText || 'ONLINE ✓').startsWith('ONLINE');"));
        assertTrue(js.contains("'OFFLINE · REPLAY'"));
        assertFalse(js.contains("DEMO REPLAY ✓"), "重播徽章不可帶有「✓ 已就緒」的連線語氣");
        assertFalse(js.contains("(data.state || 'ONLINE') + ' ✓'"), "輪詢結果為 REPLAY 時不可組出 ONLINE 徽章");
    }
}
