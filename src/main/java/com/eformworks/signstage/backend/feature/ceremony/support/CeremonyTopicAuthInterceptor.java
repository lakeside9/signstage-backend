package com.eformworks.signstage.backend.feature.ceremony.support;

import com.eformworks.signstage.backend.core.config.RemoteAddressHandshakeInterceptor;
import com.eformworks.signstage.backend.core.web.RateLimiter;
import com.eformworks.signstage.backend.feature.ceremony.entity.CeremonyEvent;
import com.eformworks.signstage.backend.feature.ceremony.repository.CeremonyEventRepository;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * WebSocket 구독 인가. JWT를 쓰지 않는다 — {@code /topic/events/{eventId}/state}를 구독하려면
 * STOMP 네이티브 헤더 {@code eventAccessKey}가 그 이벤트의 진짜 accessKey와 일치해야 한다
 * (signstage-docs business/ceremony-feature-migration-review.md 4.5절 결정). 클라이언트는 해당 경로만 구독할 수 있다.
 *
 * <p>포털(REST)과 같은 인가 원리지만, 채널 인터셉터는 Spring Security 필터에 가까운 저수준
 * 계층이라 {@code SignerPortalService}를 재사용하지 않고 리포지토리를 직접 쓴다.
 */
@Component
@RequiredArgsConstructor
public class CeremonyTopicAuthInterceptor implements ChannelInterceptor {

    private static final Pattern EVENT_STATE_TOPIC_PATTERN = Pattern.compile("^/topic/events/(\\d+)/state$");
    private static final String ACCESS_KEY_HEADER = "eventAccessKey";

    private final CeremonyEventRepository ceremonyEventRepository;
    private final RateLimiter rateLimiter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.SEND.equals(accessor.getCommand())) {
            throw new MessagingException("행사 실시간 채널은 구독만 가능합니다.");
        }
        if (accessor == null || !StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
            return message;
        }

        String destination = accessor.getDestination();
        Matcher matcher = destination != null ? EVENT_STATE_TOPIC_PATTERN.matcher(destination) : null;
        if (matcher == null || !matcher.matches()) {
            throw new MessagingException("지원하지 않는 행사 구독 경로입니다.");
        }

        // accessKey 짐작 시도는 SUBSCRIBE 반복이 주 경로라, 키 일치 검사보다 먼저 IP 기준으로
        // 막는다(핸드셰이크 IP는 RemoteAddressHandshakeInterceptor가 세션에 넣어둔다).
        Object remoteAddr = accessor.getSessionAttributes() != null
                ? accessor.getSessionAttributes().get(RemoteAddressHandshakeInterceptor.REMOTE_ADDR_ATTRIBUTE)
                : null;
        if (remoteAddr != null && !rateLimiter.tryAcquire(remoteAddr.toString())) {
            throw new MessagingException("요청이 너무 많습니다. 잠시 후 다시 시도해주세요.");
        }

        Long eventId = Long.valueOf(matcher.group(1));
        String accessKey = accessor.getFirstNativeHeader(ACCESS_KEY_HEADER);
        CeremonyEvent event = ceremonyEventRepository.findById(eventId).orElse(null);

        if (event == null || accessKey == null || !accessKey.equals(event.getAccessKey())) {
            throw new MessagingException("이 행사 상태 채널을 구독할 권한이 없습니다.");
        }

        return message;
    }
}
