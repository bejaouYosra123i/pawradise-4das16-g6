package com.pawradise.lostandfoundservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@EnableDiscoveryClient
public class LostAndFoundServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(LostAndFoundServiceApplication.class, args);
	}

}
