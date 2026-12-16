package com.sisso.corridacerta

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

    private var testOverlay: OverlayManager? = null
    private val handler = Handler(Looper.getMainLooper())
    private val hideOverlayRunnable = Runnable { testOverlay?.remove() }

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

        findViewById<Button>(R.id.btnShareAll).setOnClickListener {
            shareAllDumps()
        }

        findViewById<Button>(R.id.btnTestCard).setOnClickListener {
            triggerSimulatedOffer()
        }
    }

    private fun triggerSimulatedOffer() {
        val status = findViewById<TextView>(R.id.txtStatus)

        if (!Settings.canDrawOverlays(this)) {
            status.text = "Permissão 'Aparecer sobre outros apps' não está ativa."
            return
        }

        val fakeOffer = RideOffer(
            category = "UberX",
            isExclusivo = true,
            isVerificado = true,
            fareTotal = 18.50,
            estimatedRatePerKm = 2.15,
            bonusIncluded = 3.00,
            pickupMinutes = 4.0,
            pickupKm = 1.5,
            pickupAddress = "Av. Deputado Esteves Rodrigues, Centro",
            tripMinutes = 14.0,
            tripKm = 7.1,
            tripAddress = "Shopping Ibituruna",
            passengerRating = 4.92,
            passengerRatingCount = 148,
            isPreview = false
        )

        val criteria = CriteriaStore.load(this)
        val eval = DecisionEngine.evaluate(fakeOffer, criteria)

        if (testOverlay == null) {
            testOverlay = OverlayManager(applicationContext)
        }

        handler.removeCallbacks(hideOverlayRunnable)
        testOverlay?.show(fakeOffer, eval)
        status.text = "Exibindo card simulado por 10 segundos..."

        handler.postDelayed(hideOverlayRunnable, 10_000L)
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
        val allFiles = dumpDir.listFiles()?.toList().orEmpty()
        val offerFiles = allFiles.filter { it.name.startsWith("OFERTA_") }

        val latest = offerFiles.maxByOrNull { it.lastModified() }
            ?: allFiles.maxByOrNull { it.lastModified() }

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
        status.text = "Ofertas salvas: ${offerFiles.size} | Enviando: ${latest.name}"
    }

    private fun shareAllDumps() {
        val status = findViewById<TextView>(R.id.txtStatus)
        try {
            val dumpDir = File(filesDir, "dumps")
            val allFiles = dumpDir.listFiles()
                ?.filter { it.name != "TODOS_combinado.txt" }
                ?.sortedBy { it.lastModified() }
                .orEmpty()

            if (allFiles.isEmpty()) {
                status.text = "Nenhum dump encontrado ainda."
                return
            }

            val combined = StringBuilder()
            for (f in allFiles) {
                combined.append("===== ${f.name} =====\n")
                combined.append(f.readText())
                combined.append("\n\n")
            }

            val outFile = File(dumpDir, "TODOS_combinado.txt")
            outFile.writeText(combined.toString())

            val uri: Uri = FileProvider.getUriForFile(this, "com.sisso.corridacerta.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Compartilhar todos os dumps"))
            status.text = "Compartilhando ${allFiles.size} arquivo(s) combinados em um só."
        } catch (e: Exception) {
            status.text = "Erro ao compartilhar todos: ${e.javaClass.simpleName}: ${e.message}"
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(hideOverlayRunnable)
        testOverlay?.remove()
        super.onDestroy()
    }
}
