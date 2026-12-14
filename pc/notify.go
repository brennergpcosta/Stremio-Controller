package main

import (
	"os"
	"unsafe"

	"golang.org/x/sys/windows"
)

// Notificação do Windows saindo do ícone perto do relógio (balão, que no Windows 10/11 vira uma
// notificação normal). O systray não tem isso: acha a janela escondida dele e manda o aviso para o
// mesmo ícone (ID 100), sem mexer no resto.
type notifyIconData struct {
	Size            uint32
	Wnd             windows.Handle
	ID, Flags       uint32
	CallbackMessage uint32
	Icon            windows.Handle
	Tip             [128]uint16
	State           uint32
	StateMask       uint32
	Info            [256]uint16
	Timeout         uint32 // união com uVersion no C
	InfoTitle       [64]uint16
	InfoFlags       uint32
	GuidItem        windows.GUID
	BalloonIcon     windows.Handle
}

var (
	shell32          = windows.NewLazySystemDLL("shell32.dll")
	pFindWindowEx    = user32.NewProc("FindWindowExW")
	pShellNotifyIcon = shell32.NewProc("Shell_NotifyIconW")
)

func trayWindow() windows.Handle {
	cls, _ := windows.UTF16PtrFromString("SystrayClass")
	var h uintptr
	for {
		h, _, _ = pFindWindowEx.Call(0, h, uintptr(unsafe.Pointer(cls)), 0)
		if h == 0 {
			return 0
		}
		var pid uint32
		pGetWindowThreadProcessId.Call(h, uintptr(unsafe.Pointer(&pid)))
		if int(pid) == os.Getpid() {
			return windows.Handle(h)
		}
	}
}

func notify(msg string) {
	const (
		NIM_MODIFY              = 0x1
		NIF_INFO                = 0x10
		NIIF_NOSOUND            = 0x10
		NIIF_RESPECT_QUIET_TIME = 0x80
	)
	hwnd := trayWindow()
	if hwnd == 0 {
		logf("aviso: ícone não encontrado (%s)", msg)
		return
	}
	nid := notifyIconData{Wnd: hwnd, ID: 100, Flags: NIF_INFO, InfoFlags: NIIF_NOSOUND | NIIF_RESPECT_QUIET_TIME}
	nid.Size = uint32(unsafe.Sizeof(nid))
	copy(nid.Info[:len(nid.Info)-1], windows.StringToUTF16(msg))
	copy(nid.InfoTitle[:len(nid.InfoTitle)-1], windows.StringToUTF16("Stremio Controller"))
	if r, _, err := pShellNotifyIcon.Call(NIM_MODIFY, uintptr(unsafe.Pointer(&nid))); r == 0 {
		logf("aviso: %v (%s)", err, msg)
	}
}
