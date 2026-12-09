package app.yechan.oneday

import org.springframework.boot.fromApplication
import org.springframework.boot.with

fun main(args: Array<String>) {
    fromApplication<OnedayApplication>().with(TestcontainersConfiguration::class).run(*args)
}
