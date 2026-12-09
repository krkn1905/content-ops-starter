package com.yapilacaklar.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/** İlk açılış: adınızı girip yeni ortak liste oluşturur ya da eşinizin koduyla katılırsınız. */
@Composable
fun SetupScreen(vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf(vm.myName) }
    var code by rememberSaveable { mutableStateOf("") }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Yapılacaklar",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Listeler eşinizle ortak kullanılır: birinizin eklediğini diğeri de görür.",
                style = MaterialTheme.typography.bodyMedium,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Adınız") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                enabled = !vm.busy,
            )

            Spacer(Modifier.size(4.dp))
            Text("İlk kez kuruyorsanız", style = MaterialTheme.typography.titleMedium)
            Button(
                onClick = { vm.createFamily(name) },
                enabled = !vm.busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Yeni ortak liste oluştur") }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text("Eşiniz listeyi zaten oluşturduysa", style = MaterialTheme.typography.titleMedium)
            Text(
                "Eşinizin telefonunda Ayarlar sekmesindeki kodu buraya yazın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text("Liste kodu (ör. ABCDE-FGH23)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
                enabled = !vm.busy,
            )
            OutlinedButton(
                onClick = { vm.joinFamily(name, code) },
                enabled = !vm.busy && code.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Listeye katıl") }

            if (vm.busy) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
            vm.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
