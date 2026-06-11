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

        // v2.2: 从 task_category='milestone' 读取里程碑，带高亮标记
        List<Map<String, Object>> milestones = new ArrayList<>();
        List<PlanTask> allTasks = planTaskMapper.findByPlanId(activePlan.getPlanId());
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
                    milestone.put("description", (phase != null ? phase.getName() + " - " : "") + task.getTitle());
                    milestone.put("phase_name", phase != null ? phase.getName() : "");
                    milestone.put("highlighted", true);
                    milestone.put("color", "#FF4444");
                    milestone.put("type", "plan");
                    milestones.add(milestone);
                }
            }
        }

        // v2.0 P2: 系统内置关键节点（用户自己的 milestone 已在上面从 plan_tasks 读取）
        // 注意：不再调用 generatePresetKeyDates()，避免所有考研用户看到相同的预设日期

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

        // 日期范围覆盖当前月份
        LocalDate calNow = LocalDate.now();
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

        // v2.0: 查询日期范围内所有 Todo 明细并逐日分组
        List<Todo> allTodos = todoMapper.findByUserIdAndDueDateBetween(userId, startDate, endDate);
        Map<LocalDate, List<Todo>> todosByDate = allTodos.stream()
                .filter(t -> t.getDueDate() != null)
                .collect(java.util.stream.Collectors.groupingBy(Todo::getDueDate));

        // v2.2: 合入 daily_recurring 任务（查询时合成，不预创建 todo）
        // Fix 10: 同时合入 weekly 任务
        // 查出所有 active 阶段的 daily_recurring 任务
        LocalDate todayCal = LocalDate.now();
        List<PlanTask> dailyRecurringTasks = new ArrayList<>();
        for (PlanPhase phase : phases) {
            if (phase.getStartDate() != null && phase.getEndDate() != null
                    && !todayCal.isAfter(phase.getEndDate())) { // 阶段已开始或即将开始
                List<PlanTask> drTasks = planTaskMapper.findByPhaseIdAndCategory(
                        phase.getPhaseId(), "daily_recurring");
                // v2.2 降级: 如果无分类数据，fallback 到所有 type='daily' 的任务（旧数据兼容）
                if (drTasks.isEmpty()) {
                    List<PlanTask> all = planTaskMapper.findByPhaseId(phase.getPhaseId());
                    drTasks = all.stream()
                            .filter(t -> "daily".equals(t.getType()) || t.getTaskCategory() == null)
                            .toList();
                }
                dailyRecurringTasks.addAll(drTasks);
            }
        }

        // Fix 10: 查出所有 active 阶段的 weekly 任务
        List<PlanTask> weeklyTasks = new ArrayList<>();
        for (PlanPhase phase : phases) {
            if (phase.getStartDate() != null && phase.getEndDate() != null
                    && !todayCal.isAfter(phase.getEndDate())) {
                List<PlanTask> wkTasks = planTaskMapper.findByPhaseIdAndCategory(
                        phase.getPhaseId(), "weekly");
                weeklyTasks.addAll(wkTasks);
            }
        }

        // 按阶段名分组，方便后续获取阶段名
        Map<String, String> phaseNameMap = new HashMap<>();
        for (PlanPhase phase : phases) {
            phaseNameMap.put(phase.getPhaseId(), phase.getName());
        }

        // 建立 milestone 日期索引（快速查找某天是否有 milestone）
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

        List<Map<String, Object>> dailyTasks = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            List<Todo> dayTodos = todosByDate.getOrDefault(date, Collections.emptyList());

            // 合入 daily_recurring 任务（仅在该阶段 active 的日期范围内）
            List<Map<String, Object>> items = new ArrayList<>();
            for (Todo t : dayTodos) {
                Map<String, Object> item = new LinkedHashMap<>();
                // Fix 5: 统一字段 — todo项补齐 plan_task_id / phase_name / estimated_minutes
                item.put("id", t.getTodoId());
                item.put("plan_task_id", t.getPlanTaskId() != null ? t.getPlanTaskId() : t.getTodoId());
                item.put("title", t.getTitle());
                item.put("completed", "completed".equals(t.getStatus()));
                item.put("source", t.getSource() != null ? t.getSource() : "manual");
                item.put("phase_name", t.getStage() != null ? t.getStage() : "");
                item.put("estimated_minutes", null);
                items.add(item);
            }

            // 合入 daily_recurring 任务（查询时合成）
            for (PlanTask dr : dailyRecurringTasks) {
                // 找该任务所属的阶段日期范围
                PlanPhase taskPhase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(dr.getPhaseId()))
                        .findFirst().orElse(null);
                if (taskPhase != null && taskPhase.getStartDate() != null && taskPhase.getEndDate() != null
                        && !date.isBefore(taskPhase.getStartDate()) && !date.isAfter(taskPhase.getEndDate())) {
                    // 检查是否已存在同名 todo（避免重复）
                    boolean alreadyExists = items.stream()
                            .anyMatch(i -> dr.getTitle().equals(i.get("title")));
                    if (!alreadyExists) {
                        // Fix 4: 检查该日是否被忽略（completed=false），跳过
                        int ignoredCount = taskCompletionMapper.countIgnoredByUserAndTaskAndDate(
                                userId, dr.getTaskId(), date);
                        if (ignoredCount > 0) {
                            continue; // 该日被忽略，不显示
                        }
                        // 查询 task_completions 获取该日实际完成状态
                        int doneCount = taskCompletionMapper.countCompletedByUserAndTaskAndDate(
                                userId, dr.getTaskId(), date);
                        Map<String, Object> item = new LinkedHashMap<>();
                        // Fix 5: 统一字段 — daily_recurring 项补齐 id
                        item.put("id", dr.getTaskId());
                        item.put("plan_task_id", dr.getTaskId());
                        item.put("title", dr.getTitle());
                        item.put("completed", doneCount > 0);
                        item.put("source", "daily_recurring");
                        item.put("phase_name", phaseNameMap.getOrDefault(dr.getPhaseId(), ""));
                        item.put("estimated_minutes", dr.getEstimatedMinutes());
                        items.add(item);
                    }
                }
            }

            // Fix 10: 合入 weekly 任务（按 weekly_schedule 匹配星期）
            for (PlanTask wk : weeklyTasks) {
                if (wk.getWeeklySchedule() == null || wk.getWeeklySchedule().isBlank()) continue;
                PlanPhase taskPhase = phases.stream()
                        .filter(p -> p.getPhaseId().equals(wk.getPhaseId()))
                        .findFirst().orElse(null);
                if (taskPhase != null && taskPhase.getStartDate() != null && taskPhase.getEndDate() != null
                        && !date.isBefore(taskPhase.getStartDate()) && !date.isAfter(taskPhase.getEndDate())) {
                    // 检查日期是否匹配 weekly_schedule
                    if (matchesWeeklySchedule(date, wk.getWeeklySchedule())) {
                        boolean alreadyExists = items.stream()
                                .anyMatch(i -> wk.getTitle().equals(i.get("title")));
                        if (!alreadyExists) {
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
                    }
                }
            }

            String dateStr = date.toString();
            long completed = items.stream().filter(i -> Boolean.TRUE.equals(i.get("completed"))).count();

            Map<String, Object> dayItem = new LinkedHashMap<>();
            dayItem.put("date", dateStr);
            dayItem.put("completed", completed);
            dayItem.put("total", items.size());
            dayItem.put("items", items);

            // v2.2: milestone 高亮标记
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
        for (PlanPhase phase : planPhaseMapper.findByPlanId(plan.getPlanId())) {
            if (phase.getEndDate() != null && phase.getStartDate() != null) {
                // 阶段结束前3天标记为过渡提醒
                LocalDate transitionDate = phase.getEndDate().minusDays(3);
                if (!transitionDate.isBefore(LocalDate.now())) {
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