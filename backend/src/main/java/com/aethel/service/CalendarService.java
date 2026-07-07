package com.aethel.service;

import com.aethel.entity.Plan;
import com.aethel.entity.PlanPhase;
import com.aethel.entity.PlanTask;
import com.aethel.entity.Todo;
import com.aethel.entity.UserProfile;
import com.aethel.mapper.PlanMapper;
import com.aethel.mapper.PlanPhaseMapper;
import com.aethel.mapper.PlanTaskMapper;
import com.aethel.mapper.TaskCompletionMapper;
import com.aethel.mapper.TodoMapper;
import com.aethel.mapper.UserProfileMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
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
    private final UserProfileMapper userProfileMapper;
    private final TaskCompletionMapper taskCompletionMapper;
    private final UserDateService userDateService;
    private final TaskAggregationService taskAggregationService;

    public Map<String, Object> getCalendarPhases() {
        String userId = getCurrentUserId();

        // ── 基础数据：规划 + 阶段 + 全量任务（一次查完，避免 N+1） ──
        List<Plan> plans = planMapper.findByUserIdAndStatus(userId, "active");
        if (plans.isEmpty()) {
            return Map.of("phases", List.of(), "milestones", List.of(), "daily_tasks", List.of());
        }
        Plan activePlan = plans.get(0);
        String currentVersion = activePlan.getVersion();
        LocalDate today = userDateService.getToday(userId);
        List<PlanPhase> allPhases = planPhaseMapper.findByPlanId(activePlan.getPlanId());
        // 取当前版本阶段 + 旧版本中已自然结束的阶段
        List<PlanPhase> phases;
        if (currentVersion != null) {
            phases = allPhases.stream()
                    .filter(p -> currentVersion.equals(p.getPlanVersion())
                            || (p.getEndDate() != null && p.getEndDate().isBefore(today)))
                    .collect(java.util.stream.Collectors.toList());
        } else {
            phases = allPhases;
        }
        List<PlanTask> allTasks = planTaskMapper.findByPlanId(activePlan.getPlanId()); // 一次性查出所有任务
        Map<String, List<PlanTask>> tasksByPhase = allTasks.stream()                   // 按 phaseId 分组
                .collect(java.util.stream.Collectors.groupingBy(PlanTask::getPhaseId));
        Map<String, String> phaseNameMap = new HashMap<>();                            // phaseId → 阶段名
        for (PlanPhase phase : phases) {
            phaseNameMap.put(phase.getPhaseId(), phase.getName());
        }

        // ── 阶段列表（从 allTasks 过滤，不走 N+1） ──
        List<Map<String, Object>> phaseList = new ArrayList<>();
        for (PlanPhase phase : phases) {
            List<PlanTask> tasks = tasksByPhase.getOrDefault(phase.getPhaseId(), Collections.emptyList());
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

        // ── 里程碑（从 allTasks 过滤，不走 N+1） ──
        List<Map<String, Object>> milestones = new ArrayList<>();
        for (PlanTask task : allTasks) {
            if ("milestone".equals(task.getTaskCategory()) || "milestone".equals(task.getType())) {
                PlanPhase phase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(task.getPhaseId()))
                        .findFirst().orElse(null);
                if (phase != null && (task.getMilestoneDate() != null || phase.getStartDate() != null)) {
                    Map<String, Object> milestone = new LinkedHashMap<>();
                    milestone.put("date", task.getMilestoneDate() != null
                            ? task.getMilestoneDate().toString() : phase.getStartDate().toString());
                    milestone.put("title", task.getTitle());
                    milestone.put("description", phase.getName() + " - " + task.getTitle());
                    milestone.put("phase_name", phase.getName());
                    milestone.put("highlighted", true);
                    milestone.put("color", "#FF4444");
                    milestone.put("type", "plan");
                    milestones.add(milestone);
                }
            }
        }

        // v2.1: 自动为每个阶段起止日期生成 transition 类型里程碑
        for (PlanPhase phase : phases) {
            if (phase.getStartDate() != null) {
                boolean exists = milestones.stream().anyMatch(m -> phase.getStartDate().toString().equals(m.get("date")));
                if (!exists) {
                    milestones.add(createKeyDate(phase.getStartDate(),
                            "▶ " + phase.getName() + " 开始", "阶段开始: " + phase.getName(), "transition"));
                }
            }
            if (phase.getEndDate() != null) {
                boolean exists = milestones.stream().anyMatch(m -> phase.getEndDate().toString().equals(m.get("date")));
                if (!exists) {
                    milestones.add(createKeyDate(phase.getEndDate(),
                            "■ " + phase.getName() + " 结束", "阶段结束: " + phase.getName(), "transition"));
                }
            }
        }

        // ── 日期范围 ──
        LocalDate calNow = userDateService.getToday(userId);
        LocalDate firstOfMonth = calNow.withDayOfMonth(1);
        LocalDate lastOfMonth = calNow.withDayOfMonth(calNow.lengthOfMonth());
        LocalDate startDate = phases.stream()
                .map(PlanPhase::getStartDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(firstOfMonth);
        LocalDate endDate = phases.stream()
                .map(PlanPhase::getEndDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(lastOfMonth);
        if (startDate.isAfter(firstOfMonth)) startDate = firstOfMonth;
        if (endDate.isBefore(lastOfMonth)) endDate = lastOfMonth;

        // ── Todo 按日期分组（一次查完） ──
        List<Todo> allTodos = todoMapper.findByUserIdAndDueDateBetween(userId, startDate, endDate);
        Map<LocalDate, List<Todo>> todosByDate = allTodos.stream()
                .filter(t -> t.getDueDate() != null)
                .collect(java.util.stream.Collectors.groupingBy(Todo::getDueDate));

        // ── daily_recurring + weekly：从 allTasks 中过滤（全内存操作，0 额外 SQL） ──
        LocalDate todayCal = userDateService.getToday(userId);
        List<PlanTask> dailyRecurringTasks = new ArrayList<>();
        List<PlanTask> weeklyTasks = new ArrayList<>();
        Set<String> activePhaseIds = new HashSet<>();
        for (PlanPhase phase : phases) {
            if (phase.getStartDate() != null && phase.getEndDate() != null
                    && !todayCal.isAfter(phase.getEndDate())) {
                activePhaseIds.add(phase.getPhaseId());
            }
        }
        for (PlanTask task : allTasks) {
            if (!activePhaseIds.contains(task.getPhaseId())) continue;
            String cat = task.getTaskCategory() != null ? task.getTaskCategory() : task.getType();
            if (cat == null) continue;
            if ("daily_recurring".equals(cat) || "daily".equals(cat)) {
                dailyRecurringTasks.add(task);
            } else if ("weekly".equals(cat)) {
                weeklyTasks.add(task);
            }
        }

        // ── task_completions 一次批量查完（消除日期×任务的 N+1） ──
        List<com.aethel.entity.TaskCompletion> allCompletions =
                taskCompletionMapper.findByUserIdAndDateRange(userId, startDate, endDate);
        // 构建忽略标记集: "taskId:date" → true
        Set<String> ignoredKeySet = new HashSet<>();
        // 构建完成状态 Map: "taskId:date" → true
        Map<String, Boolean> completionStatusMap = new HashMap<>();
        for (com.aethel.entity.TaskCompletion tc : allCompletions) {
            String key = tc.getPlanTaskId() + ":" + tc.getCompletionDate();
            if (Boolean.FALSE.equals(tc.getCompleted())) {
                ignoredKeySet.add(key);
            } else {
                completionStatusMap.put(key, true);
            }
        }

        // ── milestone 日期索引 ──
        Set<String> milestoneDateSet = new HashSet<>();
        for (Map<String, Object> ms : milestones) {
            milestoneDateSet.add((String) ms.get("date"));
        }
        Map<String, String> milestoneTitleMap = new HashMap<>();
        for (PlanTask task : allTasks) {
            if ("milestone".equals(task.getTaskCategory()) && task.getMilestoneDate() != null) {
                milestoneTitleMap.put(task.getMilestoneDate().toString(), task.getTitle());
            }
        }

        // ── 逐日构建（不再有 N+1 SQL） ──
        List<Map<String, Object>> dailyTasks = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            List<Todo> dayTodos = todosByDate.getOrDefault(date, Collections.emptyList());

            List<Map<String, Object>> items = new ArrayList<>();
            for (Todo t : dayTodos) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", t.getTodoId());
                item.put("plan_task_id", t.getPlanTaskId() != null ? t.getPlanTaskId() : t.getTodoId());
                item.put("title", t.getTitle());
                item.put("completed", "completed".equals(t.getStatus()));
                item.put("source", t.getSource() != null ? t.getSource() : "manual");
                item.put("phase_name", t.getStage() != null ? t.getStage() : "");
                item.put("estimated_minutes", null);
                items.add(item);
            }

            // daily_recurring（内存查找 completion 状态）
            for (PlanTask dr : dailyRecurringTasks) {
                PlanPhase taskPhase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(dr.getPhaseId()))
                        .findFirst().orElse(null);
                if (taskPhase == null || taskPhase.getStartDate() == null || taskPhase.getEndDate() == null) continue;
                if (date.isBefore(taskPhase.getStartDate()) || date.isAfter(taskPhase.getEndDate())) continue;

                boolean alreadyExists = items.stream().anyMatch(i -> dr.getTitle().equals(i.get("title")));
                if (alreadyExists) continue;

                String completionKey = dr.getTaskId() + ":" + date;
                if (ignoredKeySet.contains(completionKey)) continue; // 被忽略

                boolean done = completionStatusMap.containsKey(completionKey);

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", dr.getTaskId());
                item.put("plan_task_id", dr.getTaskId());
                item.put("title", dr.getTitle());
                item.put("completed", done);
                item.put("source", "daily_recurring");
                item.put("phase_name", phaseNameMap.getOrDefault(dr.getPhaseId(), ""));
                item.put("estimated_minutes", dr.getEstimatedMinutes());
                items.add(item);
            }

            // weekly（内存匹配星期）
            for (PlanTask wk : weeklyTasks) {
                if (wk.getWeeklySchedule() == null || wk.getWeeklySchedule().isBlank()) continue;
                PlanPhase taskPhase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(wk.getPhaseId()))
                        .findFirst().orElse(null);
                if (taskPhase == null || taskPhase.getStartDate() == null || taskPhase.getEndDate() == null) continue;
                if (date.isBefore(taskPhase.getStartDate()) || date.isAfter(taskPhase.getEndDate())) continue;
                if (!matchesWeeklySchedule(date, wk.getWeeklySchedule())) continue;

                boolean alreadyExists = items.stream().anyMatch(i -> wk.getTitle().equals(i.get("title")));
                if (alreadyExists) continue;

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", wk.getTaskId());
                item.put("plan_task_id", wk.getTaskId());
                item.put("title", wk.getTitle());
                item.put("completed", false);
                item.put("source", "weekly");
                item.put("phase_name", phaseNameMap.getOrDefault(wk.getPhaseId(), ""));
                item.put("estimated_minutes", wk.getEstimatedMinutes());
                items.add(item);
            }

            items = taskAggregationService.getDailySnapshot(userId, date).getItems().stream()
                    .map(TaskAggregationService.TaskItem::toCalendarMap)
                    .toList();

            String dateStr = date.toString();
            long completed = items.stream().filter(i -> Boolean.TRUE.equals(i.get("completed"))).count();

            Map<String, Object> dayItem = new LinkedHashMap<>();
            dayItem.put("date", dateStr);
            dayItem.put("completed", completed);
            dayItem.put("total", items.size());
            dayItem.put("items", items);

            if (milestoneDateSet.contains(dateStr)) {
                dayItem.put("milestone_highlight", true);
                dayItem.put("milestone_title", milestoneTitleMap.get(dateStr));
            }

            dailyTasks.add(dayItem);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("phases", phaseList);
        data.put("milestones", milestones);
        data.put("daily_tasks", dailyTasks);
        return data;
    }

        /**
     * v2.0 P2: 根据用户目标生成系统内置关键节点。
     * <p>检测目标中的关键词（如"考研"），预置考研重要时间节点。</p>
     */
    private List<Map<String, Object>> generatePresetKeyDates(String userId, Plan plan) {
        List<Map<String, Object>> keyDates = new ArrayList<>();
        String goal = plan.getGoal() != null ? plan.getGoal().toLowerCase() : "";

        // 检测是否为考研目标
        boolean isExamPrep = goal.contains("考研") || goal.contains("研究生")
                || goal.contains("11408") || goal.contains("408")
                || (plan.getCurrentLevel() != null && plan.getCurrentLevel().contains("考研"));

        // 检测用户画像中的目标院校信息
        String targetSchool = null;
        try {
            UserProfile profile = userProfileMapper.findByUserId(userId);
            if (profile != null && profile.getTargetSchool() != null) {
                targetSchool = profile.getTargetSchool();
            }
        } catch (Exception e) {
            // 忽略
        }

        if (isExamPrep) {
            int currentYear = LocalDate.now().getYear();
            int examYear = LocalDate.now().getMonthValue() >= 9 ? currentYear + 1 : currentYear;

            // 考研报名（9月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 9, 24),
                    "📋 考研预报名" + (targetSchool != null ? " - " + targetSchool : ""),
                    "预报名阶段，登录研招网填写报名信息",
                    "exam"));

            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 10, 5),
                    "📋 考研正式报名",
                    "正式报名阶段，确认报考院校和专业",
                    "exam"));

            // 网上确认（11月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 11, 1),
                    "✅ 网上确认",
                    "上传照片、学历证明等材料，完成报名确认",
                    "exam"));

            // 准考证打印（12月）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear - 1, 12, 11),
                    "🖨️ 打印准考证",
                    "登录研招网下载打印准考证，建议多打印几份",
                    "exam"));

            // 初试（12月倒数第二个周末）
            LocalDate christmas = LocalDate.of(examYear - 1, 12, 25);
            int dayOfWeek = christmas.getDayOfWeek().getValue(); // 周一=1, 周日=7
            LocalDate examSaturday = christmas.minusDays(dayOfWeek == 7 ? 5 : dayOfWeek + 1);
            keyDates.add(createKeyDate(
                    examSaturday,
                    "🎯 考研初试 Day 1",
                    "上午：思想政治理论(8:30-11:30) | 下午：外国语(14:00-17:00)",
                    "exam"));
            keyDates.add(createKeyDate(
                    examSaturday.plusDays(1),
                    "🎯 考研初试 Day 2",
                    "上午：业务课一(8:30-11:30) | 下午：业务课二(14:00-17:00)",
                    "exam"));

            // 初试成绩公布（2月下旬）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear, 2, 21),
                    "📊 初试成绩公布",
                    "查询初试成绩，准备复试或调剂",
                    "exam"));

            // 国家线公布（3月中旬）
            keyDates.add(createKeyDate(
                    LocalDate.of(examYear, 3, 10),
                    "📊 国家线公布",
                    "关注各科分数线，判断是否需要调剂",
                    "exam"));
        }

        // 阶段过渡节点（从已有阶段计算）
        String currentVersion = plan.getVersion();
        LocalDate today = userDateService.getToday(userId);
        for (PlanPhase phase : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            // 只取当前版本 + 旧版本中已自然结束的阶段
            if (currentVersion != null && !currentVersion.equals(phase.getPlanVersion())
                    && (phase.getEndDate() == null || !phase.getEndDate().isBefore(today))) {
                continue;
            }
            if (phase.getEndDate() != null && phase.getStartDate() != null) {
                // 阶段结束前3天标记为过渡提醒
                LocalDate transitionDate = phase.getEndDate().minusDays(3);
                if (!transitionDate.isBefore(userDateService.getToday(userId))) {
                    keyDates.add(createKeyDate(
                            transitionDate,
                            "🔄 " + phase.getName() + " 即将结束",
                            "当前阶段即将结束，请做好进入下一阶段的准备",
                            "transition"));
                }
            }
        }

        // 按日期排序
        keyDates.sort((a, b) -> a.get("date").toString().compareTo(b.get("date").toString()));
        return keyDates;
    }

    private Map<String, Object> createKeyDate(LocalDate date, String title, String description, String type) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("date", date.toString());
        item.put("title", title);
        item.put("description", description);
        item.put("type", type);
        item.put("highlighted", "exam".equals(type) || "transition".equals(type));
        return item;
    }

    /**
     * Fix 10: 判断日期是否匹配 weekly_schedule。
     *
     * @param date           日期
     * @param weeklySchedule 调度规则（monday/tuesday/.../weekday/weekend）
     * @return true 如果匹配
     */
    private boolean matchesWeeklySchedule(LocalDate date, String weeklySchedule) {
        DayOfWeek dow = date.getDayOfWeek();
        String dayName = dow.name().toLowerCase(); // monday, tuesday, ...

        if ("weekday".equalsIgnoreCase(weeklySchedule)) {
            return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
        }
        if ("weekend".equalsIgnoreCase(weeklySchedule)) {
            return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        }
        // 精确匹配 day name
        return dayName.equals(weeklySchedule.toLowerCase());
    }

    private String getCurrentUserId() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
