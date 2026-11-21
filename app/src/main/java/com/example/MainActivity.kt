package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.bluetooth.BluetoothPrinterManager
import com.example.bluetooth.PrinterPreferences
import com.example.data.firebase.KasirRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.screens.MainPosScaffold
import com.example.ui.theme.KasirKitaTheme
import com.example.ui.viewmodel.KasirViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      KasirKitaTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var isCheckingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          currentUser = Firebase.auth.currentUser
          isCheckingAutoSignIn = false
        },
        onUnauthenticated = { isCheckingAutoSignIn = false },
        scope = scope,
      )
    } else {
      isCheckingAutoSignIn = false
    }
  }

  val user = currentUser
  when {
    user == null && isCheckingAutoSignIn -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    user == null -> {
      AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    }
    else -> {
      val uid = user.uid
      key(uid) {
        val kasirViewModel: KasirViewModel =
          viewModel(
            key = uid,
            factory =
              viewModelFactory {
                initializer {
                  val app =
                    checkNotNull(this[APPLICATION_KEY]) {
                      "APPLICATION_KEY missing from CreationExtras"
                    }
                  val databaseId = app.getString(R.string.firestore_database_id)
                  val db = FirebaseFirestore.getInstance(databaseId)
                  KasirViewModel(
                    repository = KasirRepository(db),
                    printerPreferences = PrinterPreferences(app),
                    printerManager = BluetoothPrinterManager(app),
                    currentUserId = uid,
                  )
                }
              },
          )

        MainPosScaffold(
          viewModel = kasirViewModel,
          userEmail = user.email ?: "",
          onSignOut = {
            signOut(
              credentialManager = credentialManager,
              scope = scope,
              onSignOutComplete = { currentUser = null },
            )
          },
        )
      }
    }
  }
}
