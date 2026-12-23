package com.vahitkeskin.engeldenkacanrobotmobile.data

internal expect suspend fun scanLocalRobotHost(port: Int): String?
