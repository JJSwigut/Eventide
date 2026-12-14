package com.jjswigut.eventide.repository

import org.koin.dsl.module

val repositoryModule = module {
    single { TidePredictionCache(context = get()) }
    single<NoaaRepository> {
        NoaaRepositoryImpl(
            noaaService = get(),
            weatherService = get(),
            marineService = get(),
            stationsDb = get(),
            tidePredictionCache = get(),
        )
    }
    single<FavoritesRepository> {
        FavoritesRepositoryImpl(
            stationsDb = get(),
            dispatcher = get(),
        )
    }
    single<TideAlertRepository> {
        TideAlertRepositoryImpl(
            stationsDb = get(),
            dispatcher = get(),
        )
    }
}
