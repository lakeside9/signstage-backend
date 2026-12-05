package com.eformworks.signstage.backend.feature.ceremony.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

public final class CeremonyEventDto {

    private CeremonyEventDto() {
    }

    public enum SignatureMappingLabel { ORGANIZATION, NAME }

    public static final class Request {

        public record SignatureMappingCheck(SignatureMappingLabel label) {}

        private Request() {
        }

        @Getter
        @Setter
        @NoArgsConstructor
        @AllArgsConstructor
        public static class CreateCeremonyEvent {

            @NotBlank
            private String name;

            /** TEST / MAIN. */
            @NotBlank
            private String eventType;

            private String venue;

            private LocalDateTime scheduledStartAt;

            private LocalDateTime scheduledEndAt;

            private String description;

            /**
             * 등록 시점에 바로 적용할 선택옵션. null이면(필드 자체를 안 보내면) 아무것도
             * 적용하지 않는다(기존 동작 유지) — 상세 화면의 "적용 선택옵션 저장"과 같은
             * 검증(구매한 옵션의 부분집합)을 거친다.
             */
            private List<Long> optionalFeatureIds;

            /**
             * 등록 시점에 바로 선택할 이벤트 효과 프리셋. null이면(필드 자체를 안 보내면)
             * 아무것도 선택하지 않는다. 각 항목이 요구하는 선택옵션은 위 {@code optionalFeatureIds}에
             * 포함돼 있어야 한다(같은 요청 안에서 함께 검증된다).
             */
            @Valid
            private List<CeremonyEventEffectSettingDto.Request.EffectSelection> effectSelections;
        }

        /** 이름/장소/일정/설명과 구분(TEST/REHEARSAL/MAIN)을 바꾼다. */
        @Getter
        @Setter
        @NoArgsConstructor
        @AllArgsConstructor
        public static class UpdateCeremonyEvent {

            @NotBlank
            private String name;

            /**
             * 바꿀 구분(TEST/REHEARSAL/MAIN). null이면 그대로 둔다. 바꾸면 새 구분의 생성 한도를 다시 확인한다
             * (2026-11-13).
             */
            private String eventType;

            private String venue;

            private LocalDateTime scheduledStartAt;

            private LocalDateTime scheduledEndAt;

            private String description;

            /**
             * 수정 시점에 함께 바꿀 선택옵션. null이면(필드 자체를 안 보내면) 기존 적용 목록을
             * 그대로 둔다. 빈 리스트를 명시적으로 보내면 전부 해제한다.
             */
            private List<Long> optionalFeatureIds;

            /**
             * 수정 시점에 함께 바꿀 이벤트 효과 프리셋. null이면(필드 자체를 안 보내면) 기존
             * 선택을 그대로 둔다. 빈 리스트를 명시적으로 보내면 전부 해제한다. 선택옵션을 이
             * 요청에서 함께 해제하면(위 {@code optionalFeatureIds}) 그 옵션을 요구하는 설정은
             * 여기 값과 무관하게 함께 삭제된다.
             */
            @Valid
            private List<CeremonyEventEffectSettingDto.Request.EffectSelection> effectSelections;
        }

        @Getter
        @Setter
        @NoArgsConstructor
        @AllArgsConstructor
        public static class UpdateOptionalFeatures {

            /** 이 이벤트에 켤 선택옵션 id 목록. Ceremony가 구매한 옵션의 부분집합이어야 한다. */
            @NotNull
            private List<Long> optionalFeatureIds;
        }

        @Getter
        @Setter
        @NoArgsConstructor
        @AllArgsConstructor
        public static class MapTemplate {

            @NotNull
            private Long templateId;

            /** CONTRACT / EXHIBITION. */
            @NotBlank
            private String documentRole;
        }
    }

    public static final class Response {

        private Response() {
        }

        @Getter
        @AllArgsConstructor
        public static class CeremonyEventSummary {

            private final Long id;
            private final Long ceremonyId;
            private final String name;
            private final String eventType;
            private final String status;
            private final String venue;
            private final LocalDateTime scheduledStartAt;
            private final LocalDateTime scheduledEndAt;
            private final LocalDateTime actualStartAt;
            private final LocalDateTime actualEndAt;
            private final String accessKey;
            private final String description;
            private final List<Long> optionalFeatureIds;
            /** 목록 화면의 표시 순서 — 위/아래 이동 버튼이 이 값을 그대로 다시 인덱싱해 저장한다. */
            private final Integer displayOrder;
            private final LocalDateTime createdAt;
        }

        @Getter
        @AllArgsConstructor
        public static class CeremonyTemplateSummary {

            private final Long id;
            private final Long ceremonyEventId;
            private final Long templateId;
            private final String documentRole;
            private final LocalDateTime createdAt;
        }

        /**
         * "이 서명자가 지금 완료 상태인가"를 {@code CeremonyEventService#isSignerSignatureComplete}
         * (감사 로그 기반 판정, {@code POST .../finish}가 실제로 쓰는 기준)로 그대로 계산해
         * 돌려준다. 행사제어 화면이 예전에는 "서명란에 스트로크가 있는가"로 자체 근사 판정을
         * 했는데, 스트로크는 있지만 `/complete` 호출이 실패해 감사 로그엔 완료가 안 남은
         * 경우를 놓쳐 "화면엔 완료로 보이는데 행사 종료를 누르면 거부되는" 불일치가 있었다 —
         * 이 엔드포인트가 그 근사 판정을 대체한다.
         */
        @Getter
        @AllArgsConstructor
        public static class SignerCompletionStatus {

            private final Long signerId;
            private final boolean completed;
            private final int connectionCount;
        }
    }
}
