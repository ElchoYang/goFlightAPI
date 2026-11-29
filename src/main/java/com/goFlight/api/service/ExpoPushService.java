package com.goFlight.api.service;

import com.goFlight.api.dto.push.ExpoMessage;
import com.goFlight.api.dto.push.PushTicket;


import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 封装 Expo Push API（服务端唯一出口）。
 *
 * <p>为什么放在服务端：pushToken 属于设备，客户端自己持有并发请求既能被滥用，也发不到"已经退出 App 的用户"。
 *
 * <p>注：Spring Boot 4 默认使用 Jackson 3（tools.jackson），原来的 com.fasterxml JsonNode
 * 在这里无法参与消息转换，所以统一用 Map 传递，避免 DTO 结构漂移。
 */
@Slf4j
@Service
public class ExpoPushService {

    private static final String SEND_PATH = "/--/api/v2/push/send";
    private static final String RECEIPTS_PATH = "/--/api/v2/push/getReceipts";

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient expoRestClient;

    public ExpoPushService(@Qualifier("expoRestClient") RestClient expoRestClient) {
        this.expoRestClient = expoRestClient;
    }

    /**
     * 批量发送。Expo 单次上限 100 条，这里不自动分批（demo 用途），调用方自己控制。
     */
    public List<PushTicket> send(List<ExpoMessage> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }

        List<Map<String, Object>> payload = messages.stream().map(this::toPayload).toList();

        Map<String, Object> response = expoRestClient.post()
                .uri(SEND_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(MAP_TYPE);

        List<PushTicket> tickets = parseTickets(response);
        tickets.stream().filter(t -> "error".equalsIgnoreCase(t.status()))
                .forEach(t -> log.warn("推送被拒绝: status={}, message={}, details={}",
                        t.status(), t.message(), t.details()));
        return tickets;
    }

    /**
     * 查询送达回执。Expo 要求票据产生后至少等一段时间再查，否则可能返回空。
     */
    public Map<String, Object> getReceipts(List<String> ticketIds) {
        Map<String, Object> response = expoRestClient.post()
                .uri(RECEIPTS_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ids", ticketIds))
                .retrieve()
                .body(MAP_TYPE);
        return response == null ? Map.of() : response;
    }

    /** 只放非空字段：Expo 对 null 字段比较敏感，且能让请求体更干净 */
    private Map<String, Object> toPayload(ExpoMessage message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("to", message.to());
        if (message.title() != null) {
            payload.put("title", message.title());
        }
        if (message.body() != null) {
            payload.put("body", message.body());
        }
        if (message.channelId() != null) {
            payload.put("channelId", message.channelId());
        }
        if (message.sound() != null) {
            payload.put("sound", message.sound());
        }
        if (message.badge() != null) {
            payload.put("badge", message.badge());
        }
        if (message.data() != null && !message.data().isEmpty()) {
            payload.put("data", message.data());
        }
        return payload;
    }

    /** Expo 的 data 可能是单对象（发一条）也可能是数组（发多条），errors 也可能单独返回 */
    private List<PushTicket> parseTickets(Map<String, Object> response) {
        List<PushTicket> tickets = new ArrayList<>();
        if (response == null) {
            return tickets;
        }

        Object data = response.get("data");
        if (data instanceof List<?> list) {
            list.forEach(node -> tickets.add(toTicket(node)));
        } else if (data instanceof Map<?, ?> map) {
            tickets.add(toTicket(map));
        }

        Object errors = response.get("errors");
        if (errors instanceof List<?> list) {
            list.forEach(node -> tickets.add(new PushTicket(
                    null,
                    "error",
                    asString(node instanceof Map<?, ?> m ? m.get("message") : null),
                    toDetails(node))));
        }
        return tickets;
    }

    @SuppressWarnings("unchecked")
    private PushTicket toTicket(Object node) {
        if (!(node instanceof Map<?, ?> map)) {
            return new PushTicket(null, "unknown", "unexpected response node", null);
        }
        return new PushTicket(
                asString(map.get("id")),
                asString(map.get("status")),
                asString(map.get("message")),
                toDetails(map.get("details")));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> toDetails(Object details) {
        return details instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
