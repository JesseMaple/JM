package com.main.agent;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

/** Conck 暴露给本地 Agent 接口的数据操作回调；所有方法都在 JavaFX 线程调用。 */
public interface AgentHost {
    /**
     * 在执行任何操作前向用户展示确认窗口。
     *
     * @param operationNames 中文操作名列表，例如 ["查询联系人", "修改联系人"]
     * @return true 表示用户同意，false 表示拒绝
     */
    boolean confirmAgentOperations(List<String> operationNames);

    /**
     * 执行单个已经确认过的操作。
     *
     * @param op        操作代码，例如 "search_contacts"
     * @param arguments 操作参数（没有参数时为空 JsonObject）
     */
    JsonElement executeAgentOperation(String op, JsonObject arguments) throws Exception;
}
