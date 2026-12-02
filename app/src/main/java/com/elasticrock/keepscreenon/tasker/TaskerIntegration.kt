package com.elasticrock.keepscreenon.tasker

import android.app.Activity
import android.content.Context
import android.os.Bundle
import com.elasticrock.keepscreenon.R
import com.joaomgcd.taskerpluginlibrary.action.TaskerPluginRunnerActionNoOutputOrInput
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfig
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfigHelperNoOutputOrInput
import com.joaomgcd.taskerpluginlibrary.config.TaskerPluginConfigNoInput
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResult
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultSucess
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val taskerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

class EnableKeepScreenOnHelper(config: TaskerPluginConfig<Unit>) : TaskerPluginConfigHelperNoOutputOrInput<EnableKeepScreenOnRunner>(config) {
    override val runnerClass: Class<EnableKeepScreenOnRunner> get() = EnableKeepScreenOnRunner::class.java
    override fun addToStringBlurb(input: TaskerInput<Unit>, blurbBuilder: StringBuilder) {
        blurbBuilder.append(context.getString(R.string.enables_keep_screen_on))
    }
}

class ActivityConfigEnableKeepScreenOn : Activity(), TaskerPluginConfigNoInput {
    override val context: Context get() = applicationContext
    private val taskerHelper by lazy { EnableKeepScreenOnHelper(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        taskerHelper.finishForTasker()
    }
}

class EnableKeepScreenOnRunner : TaskerPluginRunnerActionNoOutputOrInput() {
    override fun run(context: Context, input: TaskerInput<Unit>): TaskerPluginResult<Unit> {
        taskerScope.launch {
            val hiltEntryPoint = EntryPointAccessors.fromApplication(context, TaskerEntryPoint::class.java)
            hiltEntryPoint.keepScreenOnRepository().enableKeepScreenOn()
        }
        return TaskerPluginResultSucess()
    }
}

class DisableKeepScreenOnHelper(config: TaskerPluginConfig<Unit>) : TaskerPluginConfigHelperNoOutputOrInput<DisableKeepScreenOnRunner>(config) {
    override val runnerClass: Class<DisableKeepScreenOnRunner> get() = DisableKeepScreenOnRunner::class.java

    override fun addToStringBlurb(input: TaskerInput<Unit>, blurbBuilder: StringBuilder) {
        blurbBuilder.append(context.getString(R.string.disables_keep_screen_on))
    }
}

class ActivityConfigDisableKeepScreenOn : Activity(), TaskerPluginConfigNoInput {
    override val context: Context get() = applicationContext
    private val taskerHelper by lazy { DisableKeepScreenOnHelper(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        taskerHelper.finishForTasker()
    }
}

class DisableKeepScreenOnRunner : TaskerPluginRunnerActionNoOutputOrInput() {
    override fun run(context: Context, input: TaskerInput<Unit>): TaskerPluginResult<Unit> {
        taskerScope.launch {
            val hiltEntryPoint = EntryPointAccessors.fromApplication(context, TaskerEntryPoint::class.java)
            hiltEntryPoint.keepScreenOnRepository().disableKeepScreenOn()
        }
        return TaskerPluginResultSucess()
    }
}
