package com.example.sheets.core

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableAsync

@SpringBootApplication
@EnableAsync
class CoreStatementApplication

fun main(args: Array<String>) {
    runApplication<CoreStatementApplication>(*args)
}
