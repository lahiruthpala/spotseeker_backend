package com.spotseeker.copliot.service;

import com.spotseeker.copliot.model.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class HelperFunction {
    /* -------------------------------------------------------------------------
       Helper extractors – keep them inside EventService
       ------------------------------------------------------------------------- */
    /* 1. Print the whole raw payload once (before the loop) */
    public void logFullPayload(List<Map<String, Object>> rawEvents, String managerToken) {
        log.info("=== START OF RAW PAYLOAD (managerToken={}) ===", managerToken);
        for (int i = 0; i < rawEvents.size(); i++) {
            log.info("--- Event #{} ---", i + 1);
            log.info("{}", rawEvents.get(i));   // SLF4J will call toString() safely
        }
        log.info("=== END OF RAW PAYLOAD ===");
    }

    public String extractString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
//            log.info("extractString | key='{}' | value=NULL", key);
            return null;
        }
//        log.info("extractString | key='{}' | value={} | type={}",key, v, v.getClass().getSimpleName());
        return v instanceof String ? (String) v : String.valueOf(v);
    }

    public Boolean extractBoolean(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
//            log.info("extractBoolean | key='{}' | value=NULL", key);
            return null;
        }
//        log.info("extractBoolean | key='{}' | value={} | type={}",
//                key, v, v.getClass().getSimpleName());
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        return null;
    }

    public String extractNestedString(Map<String, Object> map, String parentKey, String childKey) {
        Object parent = map.get(parentKey);
        if (parent == null) {
            log.info("extractNestedString | parentKey='{}' | parent=NULL", parentKey);
            return null;
        }
        if (!(parent instanceof Map<?, ?> parentMap)) {
            log.info("extractNestedString | parentKey='{}' | not a Map, type={}", parentKey, parent.getClass().getSimpleName());
            return null;
        }
        Object child = parentMap.get(childKey);
        if (child == null) {
            log.info("extractNestedString | childKey='{}' | child=NULL", childKey);
            return null;
        }
        log.info("extractNestedString | childKey='{}' | child={} | type={}",
                childKey, child, child.getClass().getSimpleName());
        return String.valueOf(child);
    }

    public String stringFromUserTypeMap(User.UserType userType) {
        return switch (userType) {
            case ADMIN       -> "Admin";
            case PARTNER     -> "Manager";
            case COORDINATOR -> "Coordinator";
        };
    }

    public User.UserType userTypeFromString(String typeName) {
        String normalized = typeName != null ? typeName.trim().toLowerCase() : "";

        return switch (normalized) {
            case "admin"       -> User.UserType.ADMIN;
            case "manager"     -> User.UserType.PARTNER;
            case "coordinator" -> User.UserType.COORDINATOR;
            default -> throw new IllegalArgumentException("Unknown user type: " + typeName);
        };
    }
}
