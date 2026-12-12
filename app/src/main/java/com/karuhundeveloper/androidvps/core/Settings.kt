package com.karuhundeveloper.androidvps.core

import android.content.Context

/**
 * Small persisted settings that are not secrets. Tokens and passwords live in
 * EncryptedSharedPreferences instead.
 */
class Settings(ctx: Context) {

    private val prefs = ctx.getSharedPreferences("avps_settings", Context.MODE_PRIVATE)

    var webServer: String
        get() = prefs.getString("web_server", "nginx") ?: "nginx"
        set(value) = prefs.edit().putString("web_server", value).apply()

    var sshEnabled: Boolean
        get() = prefs.getBoolean("ssh_enabled", false)
        set(value) = prefs.edit().putBoolean("ssh_enabled", value).apply()

    fun port(service: ServicePort): Int =
        prefs.getInt(service.key, service.defaultPort).takeIf { it in 1024..65535 } ?: service.defaultPort

    fun setPort(service: ServicePort, port: Int): Boolean =
        prefs.edit().putInt(service.key, port).commit()

    val sshPort: Int get() = port(ServicePort.SSH)
    val webPort: Int get() = port(ServicePort.WEB)
    val nodePort: Int get() = port(ServicePort.NODE)
    val mariaPort: Int get() = port(ServicePort.MARIADB)
    val postgresPort: Int get() = port(ServicePort.POSTGRES)

    var sshPasswordAuth: Boolean
        get() = prefs.getBoolean("ssh_password_auth", false)
        set(value) = prefs.edit().putBoolean("ssh_password_auth", value).apply()

    var mariadbEnabled: Boolean
        get() = prefs.getBoolean("mariadb_enabled", false)
        set(value) = prefs.edit().putBoolean("mariadb_enabled", value).apply()

    var postgresEnabled: Boolean
        get() = prefs.getBoolean("postgres_enabled", false)
        set(value) = prefs.edit().putBoolean("postgres_enabled", value).apply()

    var tunnelProtocol: String
        get() = prefs.getString("tunnel_protocol", "auto") ?: "auto"
        set(value) = prefs.edit().putString("tunnel_protocol", value).apply()

    var tunnelMode: String
        get() = prefs.getString("tunnel_mode", "token") ?: "token"
        set(value) = prefs.edit().putString("tunnel_mode", value).apply()

    var terminalTheme: String
        get() = prefs.getString("terminal_theme", "SYSTEM") ?: "SYSTEM"
        set(value) = prefs.edit().putString("terminal_theme", value).apply()

    var terminalFontSize: Int
        get() = prefs.getInt("terminal_font_size", 13).coerceIn(9, 22)
        set(value) = prefs.edit().putInt("terminal_font_size", value.coerceIn(9, 22)).apply()

    var mcpEnabled: Boolean
        get() = prefs.getBoolean("mcp_enabled", false)
        set(value) = prefs.edit().putBoolean("mcp_enabled", value).apply()

    val mcpPort: Int get() = port(ServicePort.MCP)

    var mcpAllowLan: Boolean
        get() = prefs.getBoolean("mcp_allow_lan", false)
        set(value) = prefs.edit().putBoolean("mcp_allow_lan", value).apply()

    var mcpAllowShell: Boolean
        get() = prefs.getBoolean("mcp_allow_shell", false)
        set(value) = prefs.edit().putBoolean("mcp_allow_shell", value).apply()
}
