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

import com.aprey.jira.plugin.openpoker.Deck;
import com.aprey.jira.plugin.openpoker.EstimationGrade;
import com.aprey.jira.plugin.openpoker.EstimationUnit;
import com.aprey.jira.plugin.openpoker.IssueServiceFacade;
import com.aprey.jira.plugin.openpoker.PokerSession;
import com.aprey.jira.plugin.openpoker.PokerRequestException;
import com.aprey.jira.plugin.openpoker.SessionStatus;
import com.atlassian.activeobjects.external.ActiveObjects;
import com.atlassian.jira.user.ApplicationUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class PersistenceService {
    private static final Logger log = LoggerFactory.getLogger(PersistenceService.class);

    private final ActiveObjects activeObjects;
    private final EntityToObjConverter entityToObjConverter;
    private final QueryBuilderService queryBuilder;
    private final IssueServiceFacade issueServiceFacade;
    private final EstimationDeckService estimationDeckService;

    @Inject
    public PersistenceService(ActiveObjects activeObjects, EntityToObjConverter entityToObjConverter,
                              QueryBuilderService queryBuilderService,
                              IssueServiceFacade issueServiceFacade,
                              EstimationDeckService estimationDeckService) {
        this.activeObjects = activeObjects;
        this.entityToObjConverter = entityToObjConverter;
        this.queryBuilder = queryBuilderService;
        this.issueServiceFacade = issueServiceFacade;
        this.estimationDeckService = estimationDeckService;
    }

    public void startSession(String issueId, long userId, EstimationUnit estimationUnit) {
        activeObjects.executeInTransaction(() -> {
            if (getActiveSessionEntity(issueId).isPresent()) {
                return null;
            }
            final PokerSessionEntity session = activeObjects.create(PokerSessionEntity.class);
            session.setIssueId(issueId);
            session.setModeratorId(userId);
            session.setSessionStatus(SessionStatus.IN_PROGRESS);
            session.setUnitOfMeasure(estimationUnit);

            session.save();
            return null;
        });
    }

    public void addEstimate(String issueId, long estimatorId, int gradeId) {
        activeObjects.executeInTransaction(() -> {
            final Optional<PokerSessionEntity> sessionOpt = getActiveSessionEntity(issueId);
            if (!sessionOpt.isPresent()) {
                throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "No active estimation session");
            }
            addEstimate(sessionOpt.get(), estimatorId, gradeId);
            return null;
        });
    }

    private void addEstimate(PokerSessionEntity session, long estimatorId, int gradeId) {
        getEstimationGrade(gradeId, session.getUnitOfMeasure());
        Optional<EstimateEntity> existingEstimationOpt = findEstimate(estimatorId, session);
        if (existingEstimationOpt.isPresent()) {
            throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "You have already voted");
        }
        final EstimateEntity estimate = activeObjects.create(EstimateEntity.class);

        estimate.setEstimatorId(estimatorId);
        estimate.setGradeId(gradeId);
        estimate.setPokerSession(session);

        estimate.save();
    }

    public void stopSession(String issueId, long userId, Optional<Integer> gradeId) {
        activeObjects.executeInTransaction(() -> {
            final Optional<PokerSessionEntity> sessionOpt = getActiveSessionEntity(issueId);
            if (!sessionOpt.isPresent()) {
                throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "No active estimation session");
            }
            PokerSessionEntity session = sessionOpt.get();
            if (!Long.valueOf(userId).equals(session.getModeratorId())) {
                throw new PokerRequestException(HttpServletResponse.SC_FORBIDDEN, "Only the moderator can stop the session");
            }
            gradeId.ifPresent(id -> addEstimate(session, userId, id));

            if (session.getEstimates().length == 0) {
                deleteSessionsForIssue(issueId);
                return null;
            }

            session.setSessionStatus(SessionStatus.FINISHED);
            session.setCompletionDate(System.currentTimeMillis());

            session.save();
            return null;
        });
    }

    public Optional<String> getFinaleEstimate(String issueId) {
        return activeObjects.executeInTransaction(() ->
                findFinalEstimateEntity(issueId).map(e -> Optional.ofNullable(e.getEstimateValue()))
                                                .orElseGet(() -> issueServiceFacade.getStoryPoints(issueId)));
    }

    public void applyFinalEstimate(String issueId, int estimateId, ApplicationUser applicationUser) {
        activeObjects.executeInTransaction(() -> {
            List<PokerSessionEntity> orderedSessions = getAllSessions(issueId);
            if (orderedSessions.isEmpty()) {
                throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "No completed estimation session");
            }

            PokerSessionEntity latestSession = orderedSessions.get(0);
            if (latestSession.getSessionStatus() != SessionStatus.FINISHED) {
                throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "No completed estimation session");
            }
            EstimationGrade estimationGrade = getEstimationGrade(estimateId, latestSession.getUnitOfMeasure());

            if (estimationGrade.isApplicable()
                    && !issueServiceFacade.applyEstimate(estimationGrade.getValue(), applicationUser, issueId)) {
                throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "The issue estimate could not be updated");
            }

            saveFinalEstimate(estimationGrade.getValue(), issueId);
            deleteSessions(orderedSessions);
            return null;
        });
    }

    private EstimationGrade getEstimationGrade(int estimationId, EstimationUnit estimationUnit) {
        Deck deck = estimationDeckService.getDeck(estimationUnit);
        if (deck == null) {
            throw new PokerRequestException(HttpServletResponse.SC_CONFLICT, "Unknown estimation scale");
        }
        EstimationGrade grade = deck.getGrade(estimationId);
        if (grade == null) {
            throw new PokerRequestException(HttpServletResponse.SC_BAD_REQUEST, "Invalid estimation grade");
        }
        return grade;
    }

    private void saveFinalEstimate(String estimate, String issueId) {
        FinalEstEntity estimateEntity = getFinalEstimateEntity(issueId);
        estimateEntity.setEstimateValue(estimate);
        estimateEntity.setIssueId(issueId);

        estimateEntity.save();
    }

    private Optional<FinalEstEntity> findFinalEstimateEntity(String issueId) {
        FinalEstEntity[] estimates = activeObjects.find(FinalEstEntity.class, queryBuilder.whereIssuerId(issueId));
        if (estimates.length == 0) {
            return Optional.empty();
        }

        return Optional.of(estimates[0]);
    }

    private FinalEstEntity getFinalEstimateEntity(String issueId) {
        return findFinalEstimateEntity(issueId).orElseGet(() -> activeObjects.create(FinalEstEntity.class));
    }

    private void deleteSessionAndEstimates(PokerSessionEntity session) {
        if (session.getEstimates() != null) {
            Arrays.stream(session.getEstimates()).forEach(activeObjects::delete);
        }

        activeObjects.delete(session);
    }

    public void deleteSessions(String issueId) {
        activeObjects.executeInTransaction(() -> {
            deleteSessionsForIssue(issueId);
            return null;
        });
    }

    private void deleteSessionsForIssue(String issueId) {
        PokerSessionEntity[] sessions = activeObjects.find(PokerSessionEntity.class,
                                                queryBuilder.whereIssuerId(issueId));
        if (sessions == null) {
            return;
        }

        deleteSessions(Arrays.stream(sessions).collect(Collectors.toList()));
    }

    private void deleteSessions(List<PokerSessionEntity> sessions) {
        sessions.forEach(this::deleteSessionAndEstimates);
    }

    private Optional<EstimateEntity> findEstimate(final long estimatorId, final PokerSessionEntity session) {
        EstimateEntity[] estimates = activeObjects.find(EstimateEntity.class,
                                             queryBuilder.estimateWhereEstimatorIdAndSessionId(estimatorId, session));
        if (estimates.length == 0) {
            return Optional.empty();
        }

        return Optional.of(estimates[0]);
    }

    private Optional<PokerSessionEntity> getActiveSessionEntity(String issueId) {
        PokerSessionEntity[] sessions = activeObjects.find(PokerSessionEntity.class,
                                                queryBuilder.sessionWhereIssueIdAndStatus(issueId,
                                                                                          SessionStatus.IN_PROGRESS));
        if (sessions.length == 0) {
            return Optional.empty();
        }

        return Optional.of(sessions[0]);
    }

    public Optional<PokerSession> getActiveSession(String issueId) {
        return activeObjects.executeInTransaction(() ->
                getActiveSessionEntity(issueId).map(entityToObjConverter::toObj));
    }

    public Optional<PokerSession> getLatestCompletedSession(String issueId) {
        return activeObjects.executeInTransaction(() -> {
            Function<List<PokerSessionEntity>, Optional<PokerSessionEntity>> theLatestSessionFinder = sessionList ->
                    reverseOrderSessions(sessionList.stream())
                            .limit(1)
                            .findAny();

            return findSessionByIssueIdAndStatus(issueId, SessionStatus.FINISHED, theLatestSessionFinder).map(
                    entityToObjConverter::toObj);
        });
    }

    private List<PokerSessionEntity> getAllSessions(String issueId) {
        PokerSessionEntity[] sessions = activeObjects.find(PokerSessionEntity.class,
                                                queryBuilder.whereIssuerId(issueId));

        return reverseOrderSessions(Arrays.stream(sessions)).collect(Collectors.toList());
    }

    private Stream<PokerSessionEntity> reverseOrderSessions(Stream<PokerSessionEntity> sessions) {
        return sessions.sorted(Comparator.comparingLong(PokerSessionEntity::getCompletionDate).reversed());
    }

    private Optional<PokerSessionEntity> findSessionByIssueIdAndStatus(String issueId, SessionStatus status,
                                                                       Function<List<PokerSessionEntity>,
                                                                               Optional<PokerSessionEntity>> sessionFinder) {
        PokerSessionEntity[] sessions = activeObjects.find(PokerSessionEntity.class,
                                                queryBuilder.sessionWhereIssueIdAndStatus(issueId, status));

        if (sessions.length == 0) {
            return Optional.empty();
        }

        return sessionFinder.apply(Arrays.asList(sessions));
    }
}
