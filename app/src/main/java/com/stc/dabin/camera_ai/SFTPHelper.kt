package com.stc.dabin.camera_ai

import com.jcraft.jsch.Channel
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.FileInputStream
import java.util.Properties

class SFTPHelper// 主构造函数
    (val username: String,val remoteHost: String,val password: String) {

     private lateinit var session: Session
     private lateinit var channel: Channel
     private lateinit var  sftpChannel: ChannelSftp

    init {
        setup(username,remoteHost,password)
    }


    private fun setup(username: String, remoteHost: String, password: String){
        val jsch = JSch()
        session = jsch.getSession(username, remoteHost, 22)
        session.setPassword(password)
        val config =  Properties()
        config["StrictHostKeyChecking"] = "no"
        session.setConfig(config)
    }

    fun connect(){
        setup(username,remoteHost,password)
        // 启动会话
        session.connect()
        // 创建 SFTP 通道
        channel = session.openChannel("sftp")
        channel.connect()
        sftpChannel = channel as ChannelSftp
    }

    fun  disconnect(){
        sftpChannel.disconnect()
        channel.disconnect()
        session.disconnect()
    }


    fun uploadFileToSftp(remoteDirectory: String, localFilePath: String) {
            // 上传文件
            val localFile = FileInputStream(localFilePath)
            sftpChannel.put(localFile, "$remoteDirectory/${localFilePath.substring(localFilePath.lastIndexOf("/") + 1)}")
    }
}