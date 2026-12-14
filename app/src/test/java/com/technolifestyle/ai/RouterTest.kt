package com.technolifestyle.ai

import junit.framework.TestCase.assertTrue
import org.junit.Test

class RouterTest {
	private val rules = RoutingRules()
	private val good = Conditions(
		deviceReady = true, online = true, metered = false,
		powerSave = false, thermal = 0, cloudPolicy = CloudPolicy.ALLOWED,
	)
	
	@Test
	fun privateNeverGoesToCloud() {
		val longText = "x".repeat(10_000) // too long for the device
		val r = route(AiRequest(Kind.SUMMARY, longText, private = true), good, rules)
		assertTrue(r is Route.Blocked)
	}
	
	@Test
	fun offlineUsesDevice() {
		val r = route(AiRequest(Kind.SUMMARY, "hello"), good.copy(online = false), rules)
		assertTrue(r is Route.Device)
	}
	
	@Test
	fun notDownloadedUsesCloud() {
		val r = route(AiRequest(Kind.SHORT, "hello"), good.copy(deviceReady = false), rules)
		assertTrue(r is Route.Cloud)
	}
	
	@Test
	fun shortAndJsonStayOnDevice() {
		assertTrue(route(AiRequest(Kind.SHORT, "hello"), good, rules) is Route.Device)
		assertTrue(route(AiRequest(Kind.JSON, "hello"), good, rules) is Route.Device)
	}
	
	@Test
	fun summaryGoesToCloud() {
		val summary = TASKS.first { it.name == "summary" }.prompt
		assertTrue(route(AiRequest(Kind.SUMMARY, summary), good, rules) is Route.Cloud)
		assertTrue(deviceOk(AiRequest(Kind.SUMMARY, summary), good, rules))
	}
	
	@Test
	fun wifiOnlyOnMobileDataUsesDevice() {
		val c = good.copy(metered = true, cloudPolicy = CloudPolicy.WIFI_ONLY)
		assertTrue(route(AiRequest(Kind.SUMMARY, "hello"), c, rules) is Route.Device)
	}
}