package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TodoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarService {

    private final PlanMapper planMapper;
    private final PlanPhaseMapper planPhaseMapper;
    private final PlanTaskMapper planTaskMapper;
    private final TodoMapper todoMapper;

    public Map<String, Object> getCalendarPhases() {
        String userId = getCurrentUserId();

        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return Map.of("phases", List.of(), "milestones", List.of(), "daily_tasks", List.of());
        }
        Plan activePlan = plans.get(0);
        List<PlanPhase> phases = planPhaseMapper.findByPlanId(activePlan.getPlanId());

        List<Map<String, Object>> phaseList = new ArrayList<>();
        for (PlanPhase phase : phases) {
            List<PlanTask> tasks = planTaskMapper.findByPhaseId(phase.getPhaseId());
            long totalTasks = tasks.size();
            long completedTasks = tasks.stream().filter(t -> Boolean.TRUE.equals(t.getCompleted())).count();

            Map<String, Object> phaseData = new LinkedHashMap<>();
            phaseData.put("phase_id", phase.getPhaseId());
            phaseData.put("name", phase.getName());
            phaseData.put("start_date", phase.getStartDate() != null ? phase.getStartDate().toString() : "");
            phaseData.put("end_date", phase.getEndDate() != null ? phase.getEndDate().toString() : "");
            phaseData.put("progress", phase.getProgress() != null ? phase.getProgress().doubleValue() : 0.0);

            Map<String, Object> taskCompletion = new LinkedHashMap<>();
            taskCompletion.put("total", totalTasks);
            taskCompletion.put("completed", completedTasks);
            phaseData.put("task_completion", taskCompletion);

            phaseList.add(phaseData);
        }

        List<Map<String, Object>> milestones = new ArrayList<>();
        List<PlanTask> allTasks = planTaskMapper.findByPlanId(activePlan.getPlanId());
        for (PlanTask task : allTasks) {
            if ("milestone".equals(task.getType())) {
                PlanPhase phase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(task.getPhaseId()))
                        .findFirst().orElse(null);
                if (phase != null && phase.getStartDate() != null) {
                    Map<String, Object> milestone = new LinkedHashMap<>();
                    milestone.put("date", phase.getStartDate().toString());
                    milestone.put("title", task.getTitle());
                    milestone.put("description", phase.getName() + " - " + task.getTitle());
                    milestones.add(milestone);
                }
            }
        }

        LocalDate startDate = phases.stream()
                .map(PlanPhase::getStartDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now().minusDays(7));
        LocalDate endDate = phases.stream()
                .map(PlanPhase::getEndDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now().plusDays(30));

        var summaries = todoMapper.getDailySummary(userId, startDate, endDate);
        List<Map<String, Object>> dailyTasks = summaries.stream().map(s -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", s.getD().toString());
            item.put("completed", s.completed);
            item.put("total", s.total);
            return item;
        }).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("phases", phaseList);
        data.put("milestones", milestones);
        data.put("daily_tasks", dailyTasks);
        return data;
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}