package com.eformworks.signstage.backend.feature.ceremony.controller;

import com.eformworks.signstage.backend.core.logging.TraceIdProvider;
import com.eformworks.signstage.backend.core.security.CurrentUser;
import com.eformworks.signstage.backend.core.web.ApiResponse;
import com.eformworks.signstage.backend.feature.ceremony.dto.CeremonyEventDto;
import com.eformworks.signstage.backend.feature.ceremony.dto.CeremonyEventEffectSettingDto;
import com.eformworks.signstage.backend.feature.ceremony.dto.CeremonyEventLogDto;
import com.eformworks.signstage.backend.feature.ceremony.dto.CeremonyResultDto;
import com.eformworks.signstage.backend.core.web.DisplayOrderRequest;
import com.eformworks.signstage.backend.feature.ceremony.dto.StrokeDataDto;
import com.eformworks.signstage.backend.feature.ceremony.model.DownloadedFile;
import com.eformworks.signstage.backend.feature.ceremony.service.CeremonyEffectRuntimeService;
import com.eformworks.signstage.backend.feature.ceremony.service.CeremonyEventEffectSettingService;
import com.eformworks.signstage.backend.feature.ceremony.service.CeremonyEventService;
import com.eformworks.signstage.backend.feature.ceremony.service.CeremonyResultService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 하위 행사(CeremonyEvent, TEST/MAIN). 생성은 플랜의 유효 한도(기본값 + 추가구매)를
 * 초과하면 하드 블록된다(signstage-docs business/ceremony-billing-options-review.md 4.5절).
 * 이번 라운드는 DRAFT 생성까지만 다루고 READY/START/FINISH 전이 API는 아직 없다.
 */
@Tag(name = "Ceremony", description = "하위 행사(CeremonyEvent) API")
@RestController
@RequestMapping("/api/organizations/{organizationId}/ceremonies/{ceremonyId}/events")
@RequiredArgsConstructor
public class CeremonyEventController {

    private final CeremonyEventService ceremonyEventService;
    private final CeremonyEventEffectSettingService ceremonyEventEffectSettingService;
    private final CeremonyEffectRuntimeService ceremonyEffectRuntimeService;
    private final CeremonyResultService ceremonyResultService;
    private final TraceIdProvider traceIdProvider;

    @Operation(summary = "하위 행사 생성", description = "eventType은 TEST/MAIN. 플랜 한도를 넘으면 거부된다.")
    @PostMapping
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> createCeremonyEvent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @Valid @RequestBody CeremonyEventDto.Request.CreateCeremonyEvent request
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .createCeremonyEvent(organizationId, ceremonyId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "하위 행사 목록 조회")
    @GetMapping
    public ApiResponse<List<CeremonyEventDto.Response.CeremonyEventSummary>> findCeremonyEvents(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId
    ) {
        List<CeremonyEventDto.Response.CeremonyEventSummary> response =
                ceremonyEventService.findCeremonyEvents(organizationId, ceremonyId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "하위 행사 표시 순서 일괄 변경",
            description = "목록 화면의 위/아래 이동 버튼이 전체 배열을 원하는 순서로 다시 인덱싱해 통째로 보낸다. "
                    + "TEST/REHEARSAL/MAIN 구분과 무관하게 하나의 순서를 공유한다."
    )
    @PutMapping("/display-orders")
    public ApiResponse<List<CeremonyEventDto.Response.CeremonyEventSummary>> updateEventDisplayOrders(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @Valid @RequestBody DisplayOrderRequest.UpdateDisplayOrders request
    ) {
        List<CeremonyEventDto.Response.CeremonyEventSummary> response = ceremonyEventService
                .updateEventDisplayOrders(organizationId, ceremonyId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "하위 행사 상세 조회")
    @GetMapping("/{eventId}")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> retrieveCeremonyEvent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .retrieveCeremonyEvent(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "하위 행사 수정",
            description = "이름/장소/일정/설명만 바꾼다. 구분(TEST/MAIN)은 여기서 바꿀 수 없다. "
                    + "시작되었거나 종료된 하위 행사는 수정할 수 없다."
    )
    @PutMapping("/{eventId}")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> updateCeremonyEvent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventDto.Request.UpdateCeremonyEvent request
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .updateCeremonyEvent(organizationId, ceremonyId, eventId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "하위 행사 삭제",
            description = "시작되었거나 종료된 하위 행사는 삭제할 수 없다."
    )
    @DeleteMapping("/{eventId}")
    public ApiResponse<Void> deleteCeremonyEvent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        ceremonyEventService.deleteCeremonyEvent(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "적용 선택옵션 교체",
            description = "행사 마스터가 구매한 선택옵션의 부분집합만 지정할 수 있다. 목록 전체를 교체한다."
    )
    @PutMapping("/{eventId}/optional-features")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> updateOptionalFeatures(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventDto.Request.UpdateOptionalFeatures request
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .updateOptionalFeatures(organizationId, ceremonyId, eventId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "이벤트 효과 설정 조회", description = "(target, trigger) 분류별로 선택된 프리셋을 돌려준다.")
    @GetMapping("/{eventId}/effects/settings")
    public ApiResponse<List<CeremonyEventEffectSettingDto.Response.EffectSettingSummary>> findEffectSettings(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyEventEffectSettingDto.Response.EffectSettingSummary> response = ceremonyEventEffectSettingService
                .findEffectSettings(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "이벤트 효과 설정 교체",
            description = "선택 안 한 분류는 전부 해제된다(전체 교체). 선택한 효과가 요구하는 선택옵션이 이 "
                    + "이벤트에 적용돼 있어야 한다. DRAFT/READY일 때만 가능하다."
    )
    @PutMapping("/{eventId}/effects/settings")
    public ApiResponse<List<CeremonyEventEffectSettingDto.Response.EffectSettingSummary>> updateEffectSettings(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventEffectSettingDto.Request.UpdateEffectSelections request
    ) {
        List<CeremonyEventEffectSettingDto.Response.EffectSettingSummary> response = ceremonyEventEffectSettingService
                .updateEffectSettings(organizationId, ceremonyId, eventId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "이벤트 효과 runtime ON/OFF",
            description = "STARTED일 때만 가능하다. 비활성 정의는 ON으로 바꿀 수 없다. "
                    + "재생 명령이 아니라 설정 변경 알림(ceremony.effect.setting.changed)만 방송한다."
    )
    @PutMapping("/{eventId}/effects/runtime")
    public ApiResponse<Void> updateEffectRuntime(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventEffectSettingDto.Request.UpdateRuntimeEnabled request
    ) {
        ceremonyEffectRuntimeService.updateRuntimeEnabled(
                organizationId, ceremonyId, eventId, currentUser.userId(),
                request.getTargetType(), request.getTriggerType(), request.getRuntimeEnabled()
        );
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "전체 효과 수동 실행",
            description = "STARTED, runtime ON, 수동 실행 허용된 효과만 가능하다. 현재 완료 인원·자동 실행 이력과 "
                    + "무관하게 언제든 다시 재생할 수 있되, 짧은 시간 안에서는 rate limit으로 막는다."
    )
    @PostMapping("/{eventId}/effects/trigger")
    public ApiResponse<Void> triggerManualEffect(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventEffectSettingDto.Request.TriggerManualEffect request
    ) {
        ceremonyEffectRuntimeService.triggerManualCelebration(
                organizationId, ceremonyId, eventId, currentUser.userId(), request.getTargetType(), request.getTriggerType()
        );
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(summary = "문서 매핑", description = "DRAFT/READY일 때만 가능하다. STARTED/FINISHED는 잠긴 상태다.")
    @PostMapping("/{eventId}/templates")
    public ApiResponse<CeremonyEventDto.Response.CeremonyTemplateSummary> mapTemplate(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @Valid @RequestBody CeremonyEventDto.Request.MapTemplate request
    ) {
        CeremonyEventDto.Response.CeremonyTemplateSummary response = ceremonyEventService
                .mapTemplate(organizationId, ceremonyId, eventId, currentUser.userId(), request);
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "매핑된 문서 목록 조회")
    @GetMapping("/{eventId}/templates")
    public ApiResponse<List<CeremonyEventDto.Response.CeremonyTemplateSummary>> findMappedTemplates(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyEventDto.Response.CeremonyTemplateSummary> response = ceremonyEventService
                .findMappedTemplates(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "문서 매핑 해제",
            description = "DRAFT/READY일 때만 가능하다. Template 자신이나 서명란은 건드리지 않고 이 매핑만 지운다. "
                    + "문서를 교체하려면 이 API로 기존 매핑을 지운 뒤 새 문서로 다시 매핑한다."
    )
    @DeleteMapping("/{eventId}/templates/{mappingId}")
    public ApiResponse<Void> unmapTemplate(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @PathVariable Long mappingId
    ) {
        ceremonyEventService.unmapTemplate(organizationId, ceremonyId, eventId, mappingId, currentUser.userId());
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "READY 전이",
            description = "CONTRACT/EXHIBITION 각 1개 이상 매핑, 필수 서명란 전원 배정, "
                    + "CONTRACT/EXHIBITION 필수 서명자 구성 일치가 조건이다."
    )
    @PostMapping("/{eventId}/ready")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> transitionToReady(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .transitionToReady(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "START 전이", description = "READY 상태여야 한다.")
    @PostMapping("/{eventId}/start")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> transitionToStart(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .transitionToStart(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "FINISH 전이",
            description = "STARTED 상태여야 하고, 필수 서명자 전원이 서명을 완료해야 한다. "
                    + "관리자가 명시적으로 호출한다(자동 전이 없음)."
    )
    @PostMapping("/{eventId}/finish")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> transitionToFinish(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .transitionToFinish(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "강제종료 전이(FORCE_FINISHED)",
            description = "STARTED 상태의 TEST/REHEARSAL/MAIN 행사를 서명 완료 여부와 무관하게 강제로 끝낸다. "
                    + "강제종료 후에도 결과물(PDF)을 생성할 수 있다."
    )
    @PostMapping("/{eventId}/force-finish")
    public ApiResponse<CeremonyEventDto.Response.CeremonyEventSummary> forceFinishEvent(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        CeremonyEventDto.Response.CeremonyEventSummary response = ceremonyEventService
                .forceFinishEvent(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "서명 재요청(REPLACE)",
            description = "관리자가 한 서명자의 이 이벤트 서명 진행 상황 전체를 초기화한다(완료 여부와 무관). STARTED 상태여야 한다."
    )
    @PostMapping("/{eventId}/signers/{signerId}/replace-signature")
    public ApiResponse<Void> replaceSignerSignature(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @PathVariable Long signerId
    ) {
        ceremonyEventService.replaceSignerSignature(organizationId, ceremonyId, eventId, signerId, currentUser.userId());
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "서명 일괄 초기화 (테스트/리허설 전용)",
            description = "진행 중(STARTED)인 테스트 또는 리허설 행사에서 매핑된 모든 서명자의 서명을 한 번에 초기화한다. MAIN에는 허용하지 않는다."
    )
    @PostMapping("/{eventId}/reset-signatures")
    public ApiResponse<Void> resetAllSignatures(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        ceremonyEventService.resetAllSignatures(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "서명매핑확인",
            description = "시작 전(DRAFT/READY) 행사에서, 매핑된 서명란마다 배정된 서명자의 이름 또는 소속명(최대 20자)을 자동으로 채워 넣는다. "
                    + "이전 확인 문구는 교체하고 실제 서명은 보존한다. 진행 중이거나 종료된 행사는 거부한다."
    )
    @PostMapping("/{eventId}/signature-mapping-check")
    public ApiResponse<Void> runSignatureMappingCheck(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @RequestBody(required = false) CeremonyEventDto.Request.SignatureMappingCheck request
    ) {
        ceremonyEventService.runSignatureMappingCheck(organizationId, ceremonyId, eventId, currentUser.userId(),
                request == null ? null : request.label());
        return ApiResponse.success(null, traceIdProvider.getTraceId());
    }

    @Operation(summary = "감사 로그 조회")
    @GetMapping("/{eventId}/logs")
    public ApiResponse<List<CeremonyEventLogDto.Response.CeremonyEventLogSummary>> findEventLogs(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyEventLogDto.Response.CeremonyEventLogSummary> response = ceremonyEventService
                .findEventLogs(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "결과물 생성",
            description = "FINISHED 또는 FORCE_FINISHED 상태여야 하고, 이벤트당 1회만 생성할 수 있다. "
                    + "매핑된 CONTRACT/EXHIBITION 문서마다 서명이 그려진 PDF를 만든다."
    )
    @PostMapping("/{eventId}/results")
    public ApiResponse<List<CeremonyResultDto.Response.CeremonyResultSummary>> generateResults(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyResultDto.Response.CeremonyResultSummary> response = ceremonyResultService
                .generateResults(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(summary = "결과물 목록 조회")
    @GetMapping("/{eventId}/results")
    public ApiResponse<List<CeremonyResultDto.Response.CeremonyResultSummary>> findResults(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyResultDto.Response.CeremonyResultSummary> response = ceremonyResultService
                .findResults(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "실시간 스트로크 캐치업 조회",
            description = "행사제어 화면이 늦게 들어와도 이미 그려진 획을 이어서 볼 수 있게 한다. "
                    + "그 이후의 획은 WebSocket(SIGNATURE_STROKE_SUBMITTED)으로 이어받는다."
    )
    @GetMapping("/{eventId}/strokes")
    public ApiResponse<List<StrokeDataDto.Response.StrokeSummary>> findStrokes(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<StrokeDataDto.Response.StrokeSummary> response = ceremonyEventService
                .findStrokes(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "서명자별 완료 상태 조회",
            description = "POST .../finish가 실제로 검사하는 것과 같은 기준(감사 로그)이다 — "
                    + "행사제어 화면의 완료 표시/행사 종료 버튼 활성화는 이 값을 써야 한다."
    )
    @GetMapping("/{eventId}/signature-status")
    public ApiResponse<List<CeremonyEventDto.Response.SignerCompletionStatus>> findSignatureStatus(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId
    ) {
        List<CeremonyEventDto.Response.SignerCompletionStatus> response = ceremonyEventService
                .findSignatureStatus(organizationId, ceremonyId, eventId, currentUser.userId());
        return ApiResponse.success(response, traceIdProvider.getTraceId());
    }

    @Operation(
            summary = "결과물 파일 다운로드",
            description = "관리자 콘솔 전용 경로다(JWT+조직 소속 검증) — 서명자 포털용 다운로드는 없다."
    )
    @GetMapping("/{eventId}/results/{resultId}/file")
    public ResponseEntity<Resource> downloadResultFile(
            @AuthenticationPrincipal CurrentUser currentUser,
            @PathVariable Long organizationId,
            @PathVariable Long ceremonyId,
            @PathVariable Long eventId,
            @PathVariable Long resultId
    ) {
        DownloadedFile downloaded = ceremonyResultService
                .downloadResultFile(organizationId, ceremonyId, eventId, resultId, currentUser.userId());

        String encodedFilename = URLEncoder.encode(downloaded.originalFilename(), StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFilename)
                .body(downloaded.resource());
    }
}
