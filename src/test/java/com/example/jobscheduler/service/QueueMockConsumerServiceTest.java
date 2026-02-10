package com.example.jobscheduler.service;

import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class QueueMockConsumerServiceTest {

    @Test
    void testExtractJobInstanceId() throws Exception {
        Method method = QueueMockConsumerService.class.getDeclaredMethod("extractJobInstanceId", Map.class);
        method.setAccessible(true);

        // 1. Direct
        assertEquals(123L, invoke(method, Map.of("jobInstanceId", 123L)));
        assertEquals(123L, invoke(method, Map.of("jobInstanceId", 123)));

        // 2. Payload Map
        assertEquals(123L, invoke(method, Map.of("payload", Map.of("jobInstanceId", 123L))));

        // 3. Message Map
        assertEquals(123L, invoke(method, Map.of("message", Map.of("jobInstanceId", 123L))));

        // 4. Message -> Payload Map
        assertEquals(123L, invoke(method, Map.of("message", Map.of("payload", Map.of("jobInstanceId", 123L)))));

        // 5. Payload String (JSON)
        Map<String, Object> stringPayload = new HashMap<>();
        stringPayload.put("payload", "{\"jobInstanceId\": 123}");
        assertEquals(123L, invoke(method, stringPayload));

        // 6. Message String (JSON)
        Map<String, Object> stringMessage = new HashMap<>();
        stringMessage.put("message", "{\"jobInstanceId\": 123}");
        assertEquals(123L, invoke(method, stringMessage));

        // 7. Message -> Payload String (JSON nested in JSON)
        // message is map, payload inside is string
        Map<String, Object> msgMapPayloadStr = new HashMap<>();
        msgMapPayloadStr.put("message", Map.of("payload", "{\"jobInstanceId\": 123}"));
        assertEquals(123L, invoke(method, msgMapPayloadStr));

        // 8. Message String with nested Payload
        Map<String, Object> stringMessageNested = new HashMap<>();
        stringMessageNested.put("message", "{\"payload\": {\"jobInstanceId\": 123}}");
        assertEquals(123L, invoke(method, stringMessageNested));

        // 9. Nulls / Missing
        assertNull(invoke(method, Map.of()));
        assertNull(invoke(method, Map.of("other", 123)));
    }

    private Long invoke(Method method, Map<String, Object> arg) throws Exception {
        return (Long) method.invoke(null, arg);
    }
}
