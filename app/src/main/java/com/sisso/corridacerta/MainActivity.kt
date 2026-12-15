package com.sisso.corridacerta

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var inFuelPrice: EditText
    private lateinit var inConsumption: EditText
    private lateinit var inMaintenance: EditText
    private lateinit var inMinHour: EditText
    private lateinit var inMinKm: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        inFuelPrice = findViewById(R.id.inFuelPrice)
        inConsumption = findViewById(R.id.inConsumption)
        inMaintenance = findViewById(R.id.inMaintenance)
        inMinHour = findViewById(R.id.inMinHour)
        inMinKm = findViewById(R.id.inMinKm)

        loadCriteriaIntoFields()

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            saveCriteriaFromFields()
        }

        findViewById<Button>(R.id.btnShare).setOnClickListener {
            shareLatestDump()
        }
    }

    private fun loadCriteriaIntoFields() {
        val c = CriteriaStore.load(this)
        inFuelPrice.setText(c.fuelPricePerLiter.toString())
        inConsumption.setText(c.consumptionKmPerLiter.toString())
        inMaintenance.setText(c.maintenanceCostPerKm.toString())
        inMinHour.setText(c.minNetPerHour.toString())
        inMinKm.setText(c.minNetPerKm.toString())
    }

    private fun saveCriteriaFromFields() {
        val status = findViewById<TextView>(R.id.txtStatus)
        try {
            val c = Criteria(
                fuelPricePerLiter = inFuelPrice.text.toString().toDouble(),
                consumptionKmPerLiter = inConsumption.text.toString().toDouble(),
                maintenanceCostPerKm = inMaintenance.text.toString().toDouble(),
                minNetPerHour = inMinHour.text.toString().toDouble(),
                minNetPerKm = inMinKm.text.toString().toDouble()
            )
            CriteriaStore.save(this, c)
            status.text = "Critérios salvos."
        } catch (e: Exception) {
            status.text = "Preencha todos os campos com números válidos."
        }
    }

    private fun shareLatestDump() {
        val dumpDir = File(filesDir, "dumps")
        val status = findViewById<TextView>(R.id.txtStatus)
        val latest = dumpDir.listFiles()?.maxByOrNull { it.lastModified() }

        if (latest == null) {
            status.text = "Nenhum dump encontrado ainda."
            return
        }

        val uri: Uri = FileProvider.getUriForFile(this, "com.sisso.corridacerta.fileprovider", latest)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Compartilhar dump"))
        status.text = "Compartilhando: ${latest.name}"
    }
}
