package com.technolifestyle.ai.hybrid

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.technolifestyle.ai.CloudPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.routingStore by preferencesDataStore(name = "routing")
private val cloudPolicyKey = stringPreferencesKey("use_the_cloud")

fun cloudPolicy(context: Context): Flow<CloudPolicy> =
	context.routingStore.data.map { prefs ->
		prefs[cloudPolicyKey]
			?.let { runCatching { CloudPolicy.valueOf(it) }.getOrNull() }
			?: CloudPolicy.WIFI_ONLY
	}

suspend fun setCloudPolicy(context: Context, policy: CloudPolicy) {
	context.routingStore.edit { prefs -> prefs[cloudPolicyKey] = policy.name }
}
