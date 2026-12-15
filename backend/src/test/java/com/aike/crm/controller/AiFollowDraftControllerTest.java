package com.aike.crm.controller;

import com.aike.crm.common.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class AiFollowDraftControllerTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void parsesMissingFactsAsEmptyListsAndRejectsMalformedOutput() throws Exception {
        var controller = new AiFollowDraftController(mapper, "http://127.0.0.1:1", "test");
        var result = controller.parseDraft("{\"summary\":\"客户询问交期\",\"needs\":[],\"concerns\":[],\"todos\":[]}");
        assertEquals("客户询问交期", result.summary());
        assertTrue(result.todos().isEmpty());
        assertThrows(BusinessException.class, () -> controller.parseDraft("{\"summary\":\"摘要\",\"needs\":\"假的列表\",\"concerns\":[],\"todos\":[]}"));
        assertThrows(BusinessException.class, () -> controller.parseDraft("{\"summary\":\"\",\"needs\":[],\"concerns\":[],\"todos\":[]}"));
    }

    @Test void usesConfiguredLocalModelAndReleasesSlotAfterFailure() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var count = new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/api/chat", exchange -> {
            var request = mapper.readTree(exchange.getRequestBody());
            assertEquals("test-model", request.path("model").asText());
            assertFalse(request.path("stream").asBoolean());
            assertEquals("客户说周五提供图纸", request.path("messages").get(1).path("content").asText());
            int status = count.getAndIncrement() == 0 ? 404 : 200;
            var bytes = (status == 404 ? "{}" : "{\"done\":true,\"message\":{\"content\":\"{\\\"summary\\\":\\\"客户将提供图纸\\\",\\\"needs\\\":[],\\\"concerns\\\":[],\\\"todos\\\":[\\\"周五接收图纸\\\"]}\"}}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length); exchange.getResponseBody().write(bytes); exchange.close();
        });
        server.start();
        try {
            var controller = new AiFollowDraftController(mapper, "http://127.0.0.1:" + server.getAddress().getPort(), "test-model");
            var input = new AiFollowDraftController.Input("客户说周五提供图纸");
            assertThrows(BusinessException.class, () -> controller.generate(input));
            assertNotNull(controller.generate(input));
            assertEquals(2, count.get());
        } finally { server.stop(0); }
    }
}
