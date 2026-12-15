package com.aike.crm.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 运维工具：将明文密码转换为 BCrypt 哈希。
 * 用法：java -cp <jar> com.aike.crm.security.PasswordHashTool
 * 从标准输入读取一行密码（避免写入 shell 历史），输出 BCrypt 哈希。
 */
public final class PasswordHashTool {

    private PasswordHashTool() {
    }

    public static void main(String[] args) throws Exception {
        String password;
        if (args.length > 0) {
            password = args[0];
        } else {
            System.err.print("password: ");
            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            password = reader.readLine();
        }
        if (password == null || password.isEmpty()) {
            System.err.println("empty password; aborting");
            System.exit(2);
        }
        System.out.println(new BCryptPasswordEncoder().encode(password));
    }
}
