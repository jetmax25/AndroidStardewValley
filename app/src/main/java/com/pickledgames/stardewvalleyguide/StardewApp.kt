package com.pickledgames.stardewvalleyguide

import android.app.Application
import com.facebook.drawee.backends.pipeline.Fresco
import com.google.android.gms.ads.MobileAds
import com.jakewharton.threetenabp.AndroidThreeTen
import com.pickledgames.stardewvalleyguide.dagger.*
import dagger.android.AndroidInjector
import dagger.android.DispatchingAndroidInjector
import dagger.android.HasAndroidInjector
import javax.inject.Inject

open class StardewApp : Application(), HasAndroidInjector {

    @Inject lateinit var androidInjector : DispatchingAndroidInjector<Any>
    val component: AppComponent by lazy {
        DaggerAppComponent
                .builder()
                .appModule(AppModule(this))
                .databaseModule(DatabaseModule())
                .repositoryModule(RepositoryModule())
                .build()
    }

    override fun onCreate() {
        super.onCreate()
        component.inject(this)
        AndroidThreeTen.init(this)
        Fresco.initialize(this)
        initializeAds()
    }

    /**
     * Starts the Google Mobile Ads SDK once per process. Ad behaviour is
     * otherwise unchanged (the ads rework is sprint 8). Open so a Robolectric
     * test application can record the call without touching the real SDK.
     *
     * S8 must move this behind UMP consent and the Pro check, as iOS does
     * (`AdHostController.swift:262`, `:341-342`).
     */
    protected open fun initializeAds() {
        MobileAds.initialize(this) {}
    }


    override fun androidInjector(): AndroidInjector<Any> {
        return androidInjector
    }

    companion object {
        const val PREFS = "PREFS"
    }
}
