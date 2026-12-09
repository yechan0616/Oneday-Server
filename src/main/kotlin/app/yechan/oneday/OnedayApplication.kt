package app.yechan.oneday

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class OnedayApplication

fun main(args: Array<String>) {
    runApplication<OnedayApplication>(*args)
}
