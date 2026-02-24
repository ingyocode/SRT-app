package com.example.srtapp.data.repository

import com.example.srtapp.data.api.*
import com.example.srtapp.data.model.*

class TrainRepository(
    private val authRepository: AuthRepository,
    private val settings: SettingsRepository,
) {
    // ─── Search ───

    suspend fun searchTrains(
        railType: String,
        dep: String,
        arr: String,
        date: String,
        time: String,
        totalPassengers: Int,
        options: List<String>,
    ): Result<List<Any>> {
        return try {
            if (railType == "SRT") {
                val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
                val trains = api.searchTrain(
                    dep = dep,
                    arr = arr,
                    date = date,
                    time = time,
                    passengers = listOf(SrtPassenger(SrtPassengerType.ADULT, totalPassengers)),
                    availableOnly = false,
                )
                Result.success(trains)
            } else {
                val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
                val trainType = if ("ktx" in options) KtxTrainType.KTX else KtxTrainType.ALL
                val trains = api.searchTrain(
                    dep = dep,
                    arr = arr,
                    date = date,
                    time = time,
                    trainType = trainType,
                    passengers = listOf(KtxPassenger(KtxPassengerType.ADULT, totalPassengers)),
                    includeNoSeats = true,
                )
                Result.success(trains)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Reserve ───

    suspend fun reserveSrt(
        train: SRTTrain,
        passengers: List<SrtPassenger>,
        option: SeatOption,
    ): Result<SRTReservation> {
        return try {
            val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
            val reservation = api.reserve(train, passengers, option)
            Result.success(reservation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reserveKtx(
        train: KorailTrain,
        passengers: List<KtxPassenger>,
        option: SeatOption,
    ): Result<KorailReservation> {
        return try {
            val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
            val reservation = api.reserve(train, passengers, option)
            Result.success(reservation)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Get Reservations ───

    suspend fun getReservations(railType: String): Result<List<Any>> {
        return try {
            if (railType == "SRT") {
                val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
                Result.success(api.getReservations())
            } else {
                val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
                Result.success(api.getReservations())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getKtxTickets(): Result<List<KorailTicket>> {
        return try {
            val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
            Result.success(api.getTickets())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Cancel ───

    suspend fun cancelSrt(reservationNumber: String): Result<Boolean> {
        return try {
            val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
            Result.success(api.cancel(reservationNumber))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelKtx(reservation: KorailReservation): Result<Boolean> {
        return try {
            val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
            Result.success(api.cancel(reservation))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Pay ───

    suspend fun paySrt(reservation: SRTReservation): Result<Boolean> {
        return try {
            val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
            val birthday = settings.getCardBirthday()
            val result = api.payWithCard(
                reservation,
                settings.getCardNumber(),
                settings.getCardPassword(),
                birthday,
                settings.getCardExpire(),
                0,
                if (birthday.length == 6) "J" else "S",
            )
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun payKtx(reservation: KorailReservation): Result<Boolean> {
        return try {
            val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
            val birthday = settings.getCardBirthday()
            val result = api.payWithCard(
                reservation,
                settings.getCardNumber(),
                settings.getCardPassword(),
                birthday,
                settings.getCardExpire(),
                0,
                if (birthday.length == 6) "J" else "S",
            )
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Refund ───

    suspend fun refundSrt(reservation: SRTReservation): Result<Boolean> {
        return try {
            val api = authRepository.getSrtApi() ?: throw SRTNotLoggedInError()
            Result.success(api.refund(reservation))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refundKtx(ticket: KorailTicket): Result<Boolean> {
        return try {
            val api = authRepository.getKorailApi() ?: throw NeedToLoginError()
            Result.success(api.refund(ticket))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ─── Clear NetFunnel ───

    fun clearSrt() {
        authRepository.getSrtApi()?.clear()
    }
}
