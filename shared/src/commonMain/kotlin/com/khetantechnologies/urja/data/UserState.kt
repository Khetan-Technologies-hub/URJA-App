package com.khetantechnologies.urja.data

import com.khetantechnologies.urja.model.EventRegistration
import com.khetantechnologies.urja.model.GoodieItem
import com.khetantechnologies.urja.model.PointTransaction
import com.khetantechnologies.urja.model.RedeemedVoucher
import com.khetantechnologies.urja.model.UserPrediction
import com.khetantechnologies.urja.model.VenueCheckInRecord
import kotlinx.serialization.Serializable

@Serializable
data class UserState(
    val registrations: List<EventRegistration> = emptyList(),
    val predictions: Map<String, UserPrediction> = emptyMap(),
    val checkIns: Map<String, VenueCheckInRecord> = emptyMap(),
    val transactions: List<PointTransaction> = emptyList(),
    val redeemedVouchers: List<RedeemedVoucher> = emptyList(),
    val starredMatchIds: List<String> = emptyList(),
    val claimedBonusIds: List<String> = emptyList(),
)

class UserStatePersistenceException(
    operation: String,
    cause: Throwable,
) : Exception("Unable to $operation user state.", cause)
