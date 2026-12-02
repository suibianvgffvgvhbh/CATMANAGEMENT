package com.campuscat;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校喵守护信息管理系统 - 启动类
 *
 * @author 喵星守护开发小组
 */
@SpringBootApplication
@MapperScan("com.campuscat.mapper")
public class XiaomiaoApplication {

    public static void main(String[] args) {
        SpringApplication.run(XiaomiaoApplication.class, args);
        System.out.println("\n🐾 校喵守护服务启动成功 → http://localhost:8080\n");
    }
}
