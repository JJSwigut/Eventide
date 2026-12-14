package com.jjswigut.eventide.di

import com.google.firebase.analytics.FirebaseAnalytics
import com.jjswigut.eventide.alerts.TideAlertScheduler
import com.jjswigut.eventide.analytics.EventideAnalytics
import com.jjswigut.eventide.analytics.FirebaseEventideAnalytics
import com.jjswigut.eventide.dispatchers.Dispatcher
import com.jjswigut.stonks.dispatchers.DispatcherImpl
import org.koin.dsl.module

val coreModule = module {
    single { FirebaseEventideAnalytics(FirebaseAnalytics.getInstance(get())) }
    single<EventideAnalytics> { get<FirebaseEventideAnalytics>() }
    single<Dispatcher> {
        DispatcherImpl()
    }
    single {
        TideAlertScheduler(context = get())
    }
}
