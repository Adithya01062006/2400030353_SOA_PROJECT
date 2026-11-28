package com.subtrack.subscriptionservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

@FeignClient(name = "NOTIFICATION-SERVICE")
public interface NotificationClient {

    @GetMapping("/api/notifications/user/{userId}")
    List<Map<String, Object>> getNotificationsByUserId(@PathVariable("userId") Long userId);

    @GetMapping("/api/notifications/unread-count/{userId}")
    Map<String, Long> getUnreadCount(@PathVariable("userId") Long userId);

    @GetMapping("/api/notifications/admin/recent")
    List<Map<String, Object>> getRecentSentNotifications();
}
