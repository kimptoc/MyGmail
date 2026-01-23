package com.mygmail.shared

import com.mygmail.shared.repository.IosAuthRepository
import platform.UIKit.UIViewController

object IosDependencies {
    fun getAuthRepository(rootViewController: UIViewController): IosAuthRepository {
        return IosAuthRepository(rootViewController)
    }
}
