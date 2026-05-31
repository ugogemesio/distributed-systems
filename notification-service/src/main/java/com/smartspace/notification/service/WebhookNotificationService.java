package com.smartspace.notification.service;

import com.smartspace.notification.dto.CheckinEventMessage;
import reactor.core.publisher.Mono;

public interface WebhookNotificationService {

    Mono<Void> sendNotification(CheckinEventMessage event);
}
