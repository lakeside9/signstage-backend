package com.eformworks.signstage.backend.feature.ceremony.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.eformworks.signstage.backend.core.error.ApplicationException;
import com.eformworks.signstage.backend.feature.ceremony.entity.*;
import com.eformworks.signstage.backend.feature.ceremony.repository.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class SignerPortalServiceTest {
    @Mock CeremonyEventRepository events;
    @Mock SignerRepository signers;
    @Mock CeremonyTemplateRepository mappings;
    @Mock TemplateFieldRepository fields;
    @Mock StrokeDataRepository strokes;
    @Mock CeremonyEventLogRepository logs;
    @Mock CeremonyEventSignerStateService states;
    @Mock CeremonyRealtimeNotifier notifier;
    @InjectMocks SignerPortalService portal;

    private final CeremonyEvent event = mock(CeremonyEvent.class);
    private final Signer signer = mock(Signer.class);
    private final TemplateField field = mock(TemplateField.class);

    @BeforeEach
    void startEvent() {
        Ceremony ceremony = mock(Ceremony.class);
        when(events.findByAccessKeyForUpdate("event")).thenReturn(Optional.of(event));
        when(signers.findByAccessKey("signer")).thenReturn(Optional.of(signer));
        when(signer.getCeremony()).thenReturn(ceremony);
        when(event.getCeremony()).thenReturn(ceremony);
        when(event.getStatus()).thenReturn(CeremonyEventStatus.STARTED);
        when(event.getId()).thenReturn(1L);
        when(signer.getId()).thenReturn(2L);
        CeremonyTemplate mapping = mock(CeremonyTemplate.class);
        Template template = mock(Template.class);
        when(mapping.getTemplate()).thenReturn(template);
        when(template.getId()).thenReturn(3L);
        when(mappings.findAllByCeremonyEventIdAndDocumentRole(1L, TemplateDocumentRole.CONTRACT)).thenReturn(List.of(mapping));
        when(fields.findAllByTemplateId(3L)).thenReturn(List.of(field));
        when(field.getSigner()).thenReturn(signer);
        when(field.getId()).thenReturn(4L);
    }

    @Test
    void invalidSecondStrokeLeavesPreviousSignatureIntact() {
        assertThatThrownBy(() -> portal.replaceSignature("event", "signer", 4L, List.of("[[0,0]]", "{\"text\":\"name\"}")))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(strokes, notifier, states);
    }

    @Test
    void rejectsFieldOutsideAssignedContract() {
        assertThatThrownBy(() -> portal.replaceSignature("event", "signer", 99L, List.of("[[0,0]]")))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(strokes, notifier, states);
    }

    @Test
    void optionalOnlyAssignmentCompletesWhenDrawn() {
        when(strokes.existsByCeremonyEventIdAndSignerIdAndTemplateFieldId(1L, 2L, 4L)).thenReturn(true);
        CeremonyEventLog log = mock(CeremonyEventLog.class);
        when(logs.save(any())).thenReturn(log);
        when(log.getId()).thenReturn(5L);
        TransactionSynchronizationManager.initSynchronization();
        try {
            var result = portal.replaceSignature("event", "signer", 4L, List.of("[[0,0],[1,1]]", "[[0.3,0.5]]"));
            assertThat(result).extracting(stroke -> stroke.getStrokeSeq()).containsExactly(0, 1);
            verify(strokes).deleteAllByCeremonyEventIdAndSignerIdAndTemplateFieldId(1L, 2L, 4L);
            verify(states).markCompleted(event, signer, 5L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
