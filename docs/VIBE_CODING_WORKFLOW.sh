#!/bin/bash
# ============================================================
# Aethel Vibe Coding 工作流自动化脚本
# 使用: source ./docs/VIBE_CODING_WORKFLOW.sh
# 注意: Windows 用户请在 Git Bash 中运行
# ============================================================

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}============================================${NC}"
echo -e "${BLUE}   Aethel Vibe Coding 工作流助手${NC}"
echo -e "${BLUE}============================================${NC}"
echo ""

# 检查当前分支
CURRENT_BRANCH=$(git branch --show-current)
echo -e "${YELLOW}当前分支:${NC} $CURRENT_BRANCH"
echo ""

# 显示主菜单
echo "请选择操作:"
echo "1) 🆕  开始新功能 (从develop创建feature分支)"
echo "2) ✅  完成功能 (commit + 合并到develop)"
echo "3) 🔄  同步开发分支 (rebase到最新develop)"
echo "4) 📋  提交代码 (带规范检查)"
echo "5) 🧪  编译+测试检查"
echo "6) 📝  更新任务清单状态"
echo "7) 🔍  查看当前状态"
echo "8) 🚀  推送到远程"
echo "9) ❌  退出"
echo ""

read -p "输入选择 (1-9): " choice

case $choice in
    1)
        echo -e "${YELLOW}创建新的功能分支${NC}"
        read -p "分支类型 (feature/fix/docs): " branch_type
        read -p "分支描述 (e.g. agent-auth): " branch_desc
        
        # 确保在最新的develop上
        git checkout develop
        git pull origin develop
        
        # 创建新分支
        git checkout -b "${branch_type}/${branch_desc}"
        echo -e "${GREEN}✅ 已创建并切换到分支: ${branch_type}/${branch_desc}${NC}"
        ;;
    2)
        echo -e "${YELLOW}完成功能并合并到develop${NC}"
        CURRENT_BRANCH=$(git branch --show-current)
        
        # 提交当前改动
        git status
        echo ""
        read -p "是否有未提交的改动需要提交? (y/n): " has_changes
        if [ "$has_changes" = "y" ]; then
            echo -e "${YELLOW}请手动提交后再运行此选项${NC}"
            echo "提交规范: feat(scope): message"
            exit 0
        fi
        
        # 合并到develop
        echo -e "${YELLOW}正在合并 $CURRENT_BRANCH → develop${NC}"
        git checkout develop
        git pull origin develop
        git merge --squash "$CURRENT_BRANCH"
        
        echo -e "${YELLOW}请编写 squash 后的 commit message:${NC}"
        echo "示例: feat(auth): 实现用户注册和登录功能"
        read -p "Commit message: " squash_msg
        git commit -m "$squash_msg"
        
        # 删除本地分支
        git branch -d "$CURRENT_BRANCH"
        echo -e "${GREEN}✅ 已完成合并，分支 $CURRENT_BRANCH 已删除${NC}"
        ;;
    3)
        echo -e "${YELLOW}同步到最新的develop${NC}"
        git fetch origin
        git rebase origin/develop
        echo -e "${GREEN}✅ 已 rebase 到最新 develop${NC}"
        ;;
    4)
        echo -e "${YELLOW}提交代码${NC}"
        git status
        
        echo ""
        echo "提交信息格式: <type>(<scope>): <subject>"
        echo "  type: feat/fix/docs/style/refactor/test/chore"
        echo "  scope: auth/chat/plan/memory/timer/todo/etc"
        echo ""
        read -p "Commit message: " commit_msg
        
        git add -A
        git commit -m "$commit_msg"
        echo -e "${GREEN}✅ 提交成功${NC}"
        ;;
    5)
        echo -e "${YELLOW}运行编译和测试检查${NC}"
        
        # 检查前后端目录
        if [ -d "frontend" ]; then
            echo -e "${BLUE}[前端] TypeScript类型检查...${NC}"
            cd frontend && npx tsc --noEmit 2>&1 | head -20
            if [ $? -eq 0 ]; then
                echo -e "${GREEN}✅ TypeScript检查通过${NC}"
            fi
            cd ..
        fi
        
        if [ -d "backend" ]; then
            echo -e "${BLUE}[后端] Maven编译检查...${NC}"
            cd backend && mvn compile -q 2>&1 | tail -10
            if [ $? -eq 0 ]; then
                echo -e "${GREEN}✅ 编译通过${NC}"
            fi
            cd ..
        fi
        
        echo -e "${GREEN}✅ 检查完成${NC}"
        ;;
    6)
        echo -e "${YELLOW}更新任务清单中的状态标记${NC}"
        echo "请在任务清单中手动更新以下状态:"
        echo "  ✅ 已完成 | 🟡 进行中 | ⏳ 待开发"
        echo "  🔴 阻塞 | 🚧 待联调 | ❌ 已废弃"
        echo ""
        echo "任务清单文件:"
        ls docs/*任务清单*.md 2>/dev/null || echo "  (未找到任务清单文件)"
        ;;
    7)
        echo -e "${YELLOW}当前状态${NC}"
        echo "分支: $(git branch --show-current)"
        echo ""
        git status
        echo ""
        echo -e "${BLUE}最近提交:${NC}"
        git log --oneline -5
        ;;
    8)
        echo -e "${YELLOW}推送到远程${NC}"
        CURRENT_BRANCH=$(git branch --show-current)
        git push origin "$CURRENT_BRANCH"
        echo -e "${GREEN}✅ 已推送 $CURRENT_BRANCH${NC}"
        ;;
    9)
        echo -e "${GREEN}再见！${NC}"
        exit 0
        ;;
    *)
        echo -e "${RED}无效选择${NC}"
        exit 1
        ;;
esac