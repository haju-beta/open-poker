/*
 * Copyright (C) 2021  Andriy Preizner
 *
 * This file is a part of Open Poker jira plugin
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.aprey.jira.plugin.openpoker.persistence;

import com.aprey.jira.plugin.openpoker.EstimationUnit;
import com.aprey.jira.plugin.openpoker.IssueServiceFacade;
import com.aprey.jira.plugin.openpoker.PokerSession;
import com.aprey.jira.plugin.openpoker.PokerRequestException;
import com.aprey.jira.plugin.openpoker.SessionStatus;
import com.atlassian.activeobjects.external.ActiveObjects;
import com.atlassian.jira.user.ApplicationUser;
import com.atlassian.sal.api.transaction.TransactionCallback;
import java.util.Optional;
import net.java.ao.Query;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class PersistenceServiceTest {

    private static final String ISSUE_ID = "ID";
    private static final long USER_ID = 1;
    private static final long ESTIMATOR_ID = 2;
    private static final int GRADE_ID = 10;

    private final PokerSessionEntity sessionEntity = mock(PokerSessionEntity.class);
    private final EstimateEntity estimateEntity = mock(EstimateEntity.class);
    private final ActiveObjects ao = mock(ActiveObjects.class);
    private final IssueServiceFacade issueServiceFacade = mock(IssueServiceFacade.class);
    private final QueryBuilderService queryBuilder = mock(QueryBuilderService.class);
    private final Query sessionQuery = mock(Query.class);
    private final Query estimateQuery = mock(Query.class);
    private final EntityToObjConverter converter = mock(EntityToObjConverter.class);
    private final EstimationDeckService deckService = new EstimationDeckService();

    private final PersistenceService service = new PersistenceService(ao, converter, queryBuilder, issueServiceFacade,
                                                                      deckService);

    @Before
    public void executeTransactionCallbacks() {
        when(ao.executeInTransaction(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction();
        });
    }

    @Test
    public void sessionIsStarted() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(eq(PokerSessionEntity.class), eq(sessionQuery))).thenReturn(new PokerSessionEntity[]{});
        when(ao.create(eq(PokerSessionEntity.class))).thenReturn(sessionEntity);

        service.startSession(ISSUE_ID, USER_ID, EstimationUnit.FIBONACCI);

        verify(sessionEntity, times(1)).setIssueId(eq(ISSUE_ID));
        verify(sessionEntity, times(1)).setModeratorId(eq(USER_ID));
        verify(sessionEntity, times(1)).setSessionStatus(eq(SessionStatus.IN_PROGRESS));
        verify(sessionEntity, times(1)).setUnitOfMeasure(eq(EstimationUnit.FIBONACCI));
        verify(sessionEntity, times(1)).save();
    }

    @Test
    public void sessionIsAlreadyStarted() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(eq(PokerSessionEntity.class), eq(sessionQuery))).thenReturn(
                new PokerSessionEntity[]{sessionEntity});

        service.startSession(ISSUE_ID, USER_ID, EstimationUnit.FIBONACCI);

        verifyNoInteractions(sessionEntity);
        verify(ao, times(0)).create(eq(PokerSessionEntity.class));
    }

    @Test
    public void transactionFailureIsPropagated() {
        RuntimeException failure = new RuntimeException("Transaction failed");
        doThrow(failure).when(ao).executeInTransaction(any());

        assertSame(failure, assertThrows(RuntimeException.class, () -> service.getActiveSession(ISSUE_ID)));
        verifyNoInteractions(queryBuilder);
    }

    @Test
    public void newEstimateIsAdded() {
        //        TODO: replace any() with concrete equal
        when(ao.find(eq(PokerSessionEntity.class), any())).thenReturn(
                new PokerSessionEntity[]{sessionEntity});

        when(ao.find(eq(EstimateEntity.class), any())).thenReturn(new EstimateEntity[]{});
        when(ao.create(EstimateEntity.class)).thenReturn(estimateEntity);
        when(sessionEntity.getUnitOfMeasure()).thenReturn(EstimationUnit.CLASSIC_PLANNING);

        service.addEstimate("TEST-1", 12L, 12);

        verify(estimateEntity, times(1)).setEstimatorId(12L);
        verify(estimateEntity, times(1)).setGradeId(12);
        verify(estimateEntity, times(1)).setPokerSession(sessionEntity);
        verify(estimateEntity, times(1)).save();
    }

    @Test
    public void existingEstimateCannotBeReplaced() {
        //        TODO: replace any() with concrete equal
        when(ao.find(eq(PokerSessionEntity.class), any())).thenReturn(
                new PokerSessionEntity[]{sessionEntity});

        when(ao.find(eq(EstimateEntity.class), any())).thenReturn(new EstimateEntity[]{estimateEntity});
        when(sessionEntity.getUnitOfMeasure()).thenReturn(EstimationUnit.CLASSIC_PLANNING);

        assertThrows(PokerRequestException.class, () -> service.addEstimate("TEST-1", 12L, 12));

        verify(ao, times(0)).create(eq(EstimateEntity.class));
        verifyNoInteractions(estimateEntity);
    }

    @Test
    public void sessionIsStopped() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(eq(PokerSessionEntity.class), eq(sessionQuery))).thenReturn(
                new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getEstimates()).thenReturn(new EstimateEntity[]{estimateEntity});
        when(sessionEntity.getModeratorId()).thenReturn(USER_ID);

        service.stopSession(ISSUE_ID, USER_ID, Optional.empty());

        verify(sessionEntity, times(1)).setSessionStatus(SessionStatus.FINISHED);
        verify(sessionEntity, times(1)).setCompletionDate(anyLong());
        verify(sessionEntity, times(1)).save();
    }

    @Test
    public void sessionIsStoppedAndDeleted() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(PokerSessionEntity.class, sessionQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getEstimates()).thenReturn(new EstimateEntity[]{});
        when(sessionEntity.getModeratorId()).thenReturn(USER_ID);

        final Query allSessionsQuery = mock(Query.class);
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(allSessionsQuery);
        when(ao.find(PokerSessionEntity.class, allSessionsQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});

        service.stopSession(ISSUE_ID, USER_ID, Optional.empty());

        verify(ao, times(1)).executeInTransaction(any());
        verify(ao, times(1)).delete(sessionEntity);
        verify(sessionEntity, times(0)).setSessionStatus(SessionStatus.FINISHED);
        verify(sessionEntity, times(0)).setCompletionDate(anyLong());
        verify(sessionEntity, times(0)).save();
    }

    @Test
    public void allSessionsAreWithEstimatesDeleted() {
        final Query allSessionsQuery = mock(Query.class);
        final PokerSessionEntity sessionEntity2 = mock(PokerSessionEntity.class);

        when(sessionEntity2.getEstimates()).thenReturn(new EstimateEntity[]{estimateEntity});
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(allSessionsQuery);
        when(ao.find(PokerSessionEntity.class, allSessionsQuery)).thenReturn(
                new PokerSessionEntity[]{sessionEntity, sessionEntity2});

        service.deleteSessions(ISSUE_ID);

        verify(ao, times(1)).delete(sessionEntity);
        verify(ao, times(1)).delete(sessionEntity2);
        verify(ao, times(1)).delete(estimateEntity);
    }

    @Test
    public void doesNothingIfThereIsNoSessionInProgress() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(eq(PokerSessionEntity.class), eq(sessionQuery))).thenReturn(
                new PokerSessionEntity[]{});

        assertThrows(PokerRequestException.class, () -> service.stopSession(ISSUE_ID, USER_ID, Optional.empty()));
        verifyNoInteractions(sessionEntity);
    }

    @Test
    public void nonModeratorCannotStopOrSubmitEstimate() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(PokerSessionEntity.class, sessionQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getModeratorId()).thenReturn(USER_ID);

        assertThrows(PokerRequestException.class, () -> service.stopSession(ISSUE_ID, ESTIMATOR_ID, Optional.of(GRADE_ID)));
        verify(ao, times(0)).create(EstimateEntity.class);
        verify(sessionEntity, times(0)).setSessionStatus(SessionStatus.FINISHED);
    }

    @Test
    public void invalidGradeIsNotStored() {
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(PokerSessionEntity.class, sessionQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getUnitOfMeasure()).thenReturn(EstimationUnit.CLASSIC_PLANNING);

        assertThrows(PokerRequestException.class, () -> service.addEstimate(ISSUE_ID, USER_ID, 999));
        verify(ao, times(0)).create(EstimateEntity.class);
    }

    @Test
    public void failedIssueUpdatePreservesSessions() {
        Query allSessionsQuery = mock(Query.class);
        ApplicationUser user = mock(ApplicationUser.class);
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(allSessionsQuery);
        when(ao.find(PokerSessionEntity.class, allSessionsQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getSessionStatus()).thenReturn(SessionStatus.FINISHED);
        when(sessionEntity.getUnitOfMeasure()).thenReturn(EstimationUnit.CLASSIC_PLANNING);
        when(issueServiceFacade.applyEstimate("1", user, ISSUE_ID)).thenReturn(false);

        assertThrows(PokerRequestException.class, () -> service.applyFinalEstimate(ISSUE_ID, 2, user));
        verify(ao, times(0)).delete(sessionEntity);
        verify(ao, times(0)).create(FinalEstEntity.class);
    }

    @Test
    public void updatesExistingFinalEstimateWithoutCreatingAnotherEntity() {
        Query issueQuery = mock(Query.class);
        FinalEstEntity finalEstimate = mock(FinalEstEntity.class);
        ApplicationUser user = mock(ApplicationUser.class);
        prepareCompletedSession(issueQuery, user);
        when(ao.find(FinalEstEntity.class, issueQuery)).thenReturn(new FinalEstEntity[]{finalEstimate});

        service.applyFinalEstimate(ISSUE_ID, 2, user);

        verify(ao, times(0)).create(FinalEstEntity.class);
        verify(finalEstimate).setEstimateValue("1");
        verify(finalEstimate).setIssueId(ISSUE_ID);
        verify(finalEstimate).save();
    }

    @Test
    public void createsFinalEstimateWhenNoneExists() {
        Query issueQuery = mock(Query.class);
        FinalEstEntity finalEstimate = mock(FinalEstEntity.class);
        ApplicationUser user = mock(ApplicationUser.class);
        prepareCompletedSession(issueQuery, user);
        when(ao.find(FinalEstEntity.class, issueQuery)).thenReturn(new FinalEstEntity[]{});
        when(ao.create(FinalEstEntity.class)).thenReturn(finalEstimate);

        service.applyFinalEstimate(ISSUE_ID, 2, user);

        verify(ao).create(FinalEstEntity.class);
        verify(finalEstimate).setEstimateValue("1");
        verify(finalEstimate).setIssueId(ISSUE_ID);
        verify(finalEstimate).save();
    }

    @Test
    public void returnsStoredFinalEstimateWithoutLookingUpStoryPoints() {
        Query issueQuery = mock(Query.class);
        FinalEstEntity finalEstimate = mock(FinalEstEntity.class);
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(issueQuery);
        when(ao.find(FinalEstEntity.class, issueQuery)).thenReturn(new FinalEstEntity[]{finalEstimate});
        when(finalEstimate.getEstimateValue()).thenReturn("3");

        assertEquals(Optional.of("3"), service.getFinaleEstimate(ISSUE_ID));
        verifyNoInteractions(issueServiceFacade);
    }

    @Test
    public void nullStoredFinalEstimateDoesNotFallBackToStoryPoints() {
        Query issueQuery = mock(Query.class);
        FinalEstEntity finalEstimate = mock(FinalEstEntity.class);
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(issueQuery);
        when(ao.find(FinalEstEntity.class, issueQuery)).thenReturn(new FinalEstEntity[]{finalEstimate});

        assertEquals(Optional.empty(), service.getFinaleEstimate(ISSUE_ID));
        verifyNoInteractions(issueServiceFacade);
    }

    @Test
    public void looksUpStoryPointsWhenFinalEstimateDoesNotExist() {
        Query issueQuery = mock(Query.class);
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(issueQuery);
        when(ao.find(FinalEstEntity.class, issueQuery)).thenReturn(new FinalEstEntity[]{});
        when(issueServiceFacade.getStoryPoints(ISSUE_ID)).thenReturn(Optional.of("5"));

        assertEquals(Optional.of("5"), service.getFinaleEstimate(ISSUE_ID));
        verify(issueServiceFacade).getStoryPoints(ISSUE_ID);
    }

    private void prepareCompletedSession(Query issueQuery, ApplicationUser user) {
        when(queryBuilder.whereIssuerId(ISSUE_ID)).thenReturn(issueQuery);
        when(ao.find(PokerSessionEntity.class, issueQuery)).thenReturn(new PokerSessionEntity[]{sessionEntity});
        when(sessionEntity.getSessionStatus()).thenReturn(SessionStatus.FINISHED);
        when(sessionEntity.getUnitOfMeasure()).thenReturn(EstimationUnit.CLASSIC_PLANNING);
        when(issueServiceFacade.applyEstimate("1", user, ISSUE_ID)).thenReturn(true);
    }

    @Test
    public void findsActiveSession() {
        PokerSession pokerSession = PokerSession.builder().build();
        when(queryBuilder.sessionWhereIssueIdAndStatus(ISSUE_ID, SessionStatus.IN_PROGRESS)).thenReturn(sessionQuery);
        when(ao.find(eq(PokerSessionEntity.class), eq(sessionQuery))).thenReturn(
                new PokerSessionEntity[]{sessionEntity});
        when(converter.toObj(sessionEntity)).thenReturn(pokerSession);

        Optional<PokerSession> actual = service.getActiveSession(ISSUE_ID);

        assertTrue(actual.isPresent());
        assertEquals(pokerSession, actual.get());
    }
}