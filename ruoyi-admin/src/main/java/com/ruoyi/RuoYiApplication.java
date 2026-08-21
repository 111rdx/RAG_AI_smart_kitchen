package com.ruoyi;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 启动程序
 * 
 * @author ruoyi
 */
@SpringBootApplication(exclude = { DataSourceAutoConfiguration.class })
@EnableScheduling
@ComponentScan({"com.ruoyi","com.mashang", "com.ruoyi.web.controller"})
@MapperScan({"com.ruoyi.**.mapper", "com.mashang.mapper"})
public class RuoYiApplication
{
    public static void main(String[] args)
    {
        // System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(RuoYiApplication.class, args);
        System.out.println("""
                (♥◠‿◠)ﾉﾞ  码上启动成功   ლ(´ڡ`ლ)ﾞ \s
                                      _                              _                       _            \s
                                     | |                            | |                     (_)           \s
                  _ __ ___   __ _ ___| |__   __ _ _ __   __ _    ___| | ___  __ _ _ __ _ __  _ _ __   __ _\s
                 | '_ ` _ \\ / _` / __| '_ \\ / _` | '_ \\ / _` |  / _ \\ |/ _ \\/ _` | '__| '_ \\| | '_ \\ / _` |
                 | | | | | | (_| \\__ \\ | | | (_| | | | | (_| | |  __/ |  __/ (_| | |  | | | | | | | | (_| |
                 |_| |_| |_|\\__,_|___/_| |_|\\__,_|_| |_|\\__, |  \\___|_|\\___|\\__,_|_|  |_| |_|_|_| |_|\\__, |
                                                         __/ |                                        __/ |
                                                        |___/                                        |___/\s""");
    }
    @Bean
    public ChatClient.Builder chatClientBuilder(
            @Qualifier("ollamaChatModel") ChatModel chatModel
    ) {
        return ChatClient.builder(chatModel);
    }
}
