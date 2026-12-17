package com.atom13.usbnetshare

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.app.Activity
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TetheringInterface
import android.net.TetheringManager
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private const val USB_STATE = "android.hardware.usb.action.USB_STATE"
private const val MINT = 0xFF63DFB5.toInt()
private const val MUTED = 0xFFA6BBB3.toInt()

class MainActivity : Activity() {
    private lateinit var usb: TextView
    private lateinit var tether: TextView
    private lateinit var network: TextView
    private lateinit var target: TextView
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private var stopTetherUpdates: (() -> Unit)? = null
    private var usbState: Intent? = null
    private var tethered: Boolean? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            usbState = intent
            showUsb()
        }
    }
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) = showNetwork()
        override fun onLost(n: Network) = showNetwork()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == TileService.ACTION_QS_TILE) {
            openSettings()
            finish()
            return
        }
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 35) window.setDecorFitsSystemWindows(false)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }
        val scroll = ScrollView(this).apply {
            addView(page)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        setContentView(scroll)
        with(page) {
            label(R.string.app_name, 28, 0xFFF3FAF7.toInt()).apply {
                setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_usb, 0, 0, 0)
                compoundDrawablesRelative[0].setTint(MINT)
                compoundDrawablePadding = dp(12)
                isAccessibilityHeading = true
            }
            label(R.string.intro, 16, MUTED, 12)
            val panel = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xFF162C25.toInt())
                setPadding(dp(18), dp(10), dp(18), dp(10))
            }
            addView(panel, row(28))
            usb = panel.status(R.string.usb)
            tether = panel.status(R.string.tethering)
            network = panel.status(R.string.network)
            action(R.string.open_settings, true).setOnClickListener { openSettings() }
            if (Build.VERSION.SDK_INT >= 33) {
                val add = action(R.string.add_tile, false)
                add.setOnClickListener { requestTile(add) }
            } else label(R.string.manual_tile, 15, MUTED, 18)
            label(R.string.target, 13, MINT, 32)
            target = label(R.string.unavailable, 13, MUTED, 6).apply { typeface = android.graphics.Typeface.MONOSPACE }
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density + .5f).toInt()
    private fun rounded(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(20).toFloat()
        setColor(color)
    }
    private fun row(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun LinearLayout.label(res: Int, size: Int, color: Int, top: Int = 0) =
        TextView(context).apply {
            setText(res)
            textSize = size.toFloat()
            setTextColor(color)
            setLineSpacing(0f, 1.12f)
        }.also { addView(it, row(top)) }

    private fun LinearLayout.status(res: Int): TextView {
        val line = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(54)
            setPadding(0, dp(6), 0, dp(6))
        }
        addView(line, row(0))
        val title = line.label(res, 15, 0xFFE1EEE8.toInt())
        title.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        return line.label(R.string.unknown, 15, MINT).apply {
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
    }

    private fun LinearLayout.action(res: Int, primary: Boolean) = Button(context).apply {
        setText(res)
        isAllCaps = false
        textSize = 16f
        setTextColor(if (primary) 0xFF07291F.toInt() else MINT)
        background = rounded(if (primary) MINT else 0xFF19382F.toInt())
        setPadding(dp(12), dp(14), dp(12), dp(14))
        minimumHeight = dp(56)
    }.also { addView(it, row(if (primary) 28 else 12)) }

    override fun onStart() {
        super.onStart()
        if (isFinishing) return
        target.text = settingsTargets().firstOrNull()?.component?.flattenToShortString()
            ?.replace("/", "/\n") ?: getString(R.string.unavailable)
        val filter = IntentFilter(USB_STATE)
        usbState = if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
            else registerReceiver(receiver, filter)
        tethered = null
        showUsb()
        if (Build.VERSION.SDK_INT >= 36) listenForTethering()
        connectivity.registerDefaultNetworkCallback(callback, android.os.Handler(mainLooper))
        showNetwork()
    }

    override fun onStop() {
        if (::usb.isInitialized) {
            unregisterReceiver(receiver)
            connectivity.unregisterNetworkCallback(callback)
            stopTetherUpdates?.invoke()
            stopTetherUpdates = null
        }
        super.onStop()
    }

    @TargetApi(36)
    private fun listenForTethering() {
        val manager = getSystemService(TetheringManager::class.java) ?: return
        val listener = object : TetheringManager.TetheringEventCallback {
            override fun onTetheredInterfacesChanged(interfaces: Set<TetheringInterface>) {
                tethered = interfaces.any { isUsbNetwork(it.getInterface()) }
                showUsb()
            }
        }
        try {
            manager.registerTetheringEventCallback(mainExecutor, listener)
            stopTetherUpdates = { manager.unregisterTetheringEventCallback(listener) }
        } catch (_: SecurityException) {
            // Some OEMs restrict tethering reports. The USB function is only a hint.
        }
    }

    private fun showUsb() {
        val state = usbState
        val connected = state?.takeIf { it.hasExtra("connected") }?.getBooleanExtra("connected", false)
        usb.setText(when (connected) {
            true -> R.string.connected
            false -> R.string.disconnected
            null -> R.string.unknown
        })
        tether.setText(when {
            tethered == true -> R.string.active
            state?.getBooleanExtra("rndis", false) == true || state?.getBooleanExtra("ncm", false) == true -> R.string.usb_network
            tethered == false || connected == false -> R.string.inactive
            else -> R.string.unknown
        })
    }

    private fun showNetwork() {
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        network.setText(when {
            caps == null -> R.string.offline
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> R.string.vpn
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> R.string.wifi
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> R.string.mobile
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> R.string.ethernet
            else -> R.string.connected
        })
    }

    private fun openSettings() {
        for (candidate in settingsTargets()) {
            try {
                startActivity(candidate)
                return
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        Toast.makeText(this, R.string.unavailable, Toast.LENGTH_LONG).show()
    }

    @TargetApi(33)
    private fun requestTile(button: Button) {
        val manager = getSystemService(StatusBarManager::class.java)
        if (manager == null) {
            Toast.makeText(this, R.string.manual_tile, Toast.LENGTH_LONG).show()
            return
        }
        button.isEnabled = false
        manager.requestAddTileService(ComponentName(this, UsbTile::class.java), getString(R.string.tile),
            Icon.createWithResource(this, R.drawable.ic_usb), mainExecutor) { result ->
            button.isEnabled = true
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.tile_added
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.tile_exists
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> R.string.tile_declined
                else -> R.string.manual_tile
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }
}

class UsbTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile)
            subtitle = getString(R.string.tile_subtitle)
            contentDescription = getString(R.string.open_settings)
            updateTile()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        // Keep the shortcut independent of an already open launcher task.
        val intent = Intent(this, MainActivity::class.java).setAction(ACTION_QS_TILE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else startActivityAndCollapse(intent)
    }
}
