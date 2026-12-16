package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tw.edu.nccu.memedetective.ranking.BackendExecutors;

class ImageProxyControllerTest {
    private static final byte[] PNG_BYTES = new byte[] {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 1
    };

    @SuppressWarnings("unchecked")
    private static HttpResponse<InputStream> response(int status, String contentType, byte[] body, String location) {
        HttpResponse<InputStream> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(status);
        when(r.body()).thenReturn(new ByteArrayInputStream(body));
        Map<String, List<String>> h = new HashMap<>();
        if (contentType != null) h.put("Content-Type", List.of(contentType));
        if (location != null) h.put("Location", List.of(location));
        when(r.headers()).thenReturn(HttpHeaders.of(h, (a, b) -> true));
        return r;
    }

    @Test
    void choosesCanonicalAndSourceReferers() {
        assertEquals("https://www.pixiv.net/",
                ImageProxyController.chooseReferer(URI.create("https://i.pximg.net/img-original/1.png"), ""));
        assertEquals("https://www.fandom.com/",
                ImageProxyController.chooseReferer(URI.create("https://static.wikia.nocookie.net/meme/a.jpg"), ""));
        assertEquals("https://meme.fandom.com/wiki/Doge",
                ImageProxyController.chooseReferer(URI.create("https://static.wikia.nocookie.net/meme/a.jpg"),
                        "https://meme.fandom.com/wiki/Doge"));
        assertEquals("https://www.sucai999.com/sucai/1.html",
                ImageProxyController.chooseReferer(URI.create("https://t.sucai999.com/a.png"),
                        "https://www.sucai999.com/sucai/1.html"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void rescuesRefererProtectedImageAndCachesSafeHeaders() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(inv -> {
            HttpRequest req = inv.getArgument(0);
            String ref = req.headers().firstValue("Referer").orElse("");
            if (ref.startsWith("https://www.sucai999.com/")) {
                return response(200, "image/png", PNG_BYTES, null);
            }
            return response(403, "text/html", "forbidden".getBytes(StandardCharsets.UTF_8), null);
        });

        ImageProxyController ctrl = new ImageProxyController(client, u -> true, BackendExecutors.shared().timeoutScheduler());
        ResponseEntity<byte[]> res = ctrl.proxy("https://t.sucai999.com/pic.png", "https://www.sucai999.com/sucai/1.html");
        assertEquals(HttpStatus.OK, res.getStatusCode());
        assertEquals("image/png", res.getHeaders().getContentType().toString());
        assertEquals("nosniff", res.getHeaders().getFirst("X-Content-Type-Options"));
        assertArrayEquals(PNG_BYTES, res.getBody());
    }

    @Test
    @SuppressWarnings("unchecked")
    void blocksPrivateHostsAndRejectsHtmlOrSvgPayloads() throws Exception {
        HttpClient client = mock(HttpClient.class);
        ImageProxyController ctrl = new ImageProxyController(client,
                u -> !"internal.test".equals(u.getHost()),
                BackendExecutors.shared().timeoutScheduler());

        assertEquals(HttpStatus.FORBIDDEN, ctrl.proxy("file:///etc/passwd", "").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, ctrl.proxy("http://internal.test/a.png", "").getStatusCode());
        verify(client, never()).send(any(), any());

        HttpResponse<InputStream> svgResp = response(200, "image/svg+xml",
                "<svg><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8), null);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn((HttpResponse) svgResp);
        assertEquals(HttpStatus.BAD_GATEWAY, ctrl.proxy("https://cdn.test/evil.svg", "").getStatusCode());
    }
}
