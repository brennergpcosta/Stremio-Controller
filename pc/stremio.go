package main

import (
	"context"
	_ "embed"
	"encoding/json"
	"errors"
	"os"
	"os/exec"
	"strings"
	"sync"
	"syscall"
	"time"
	"unsafe"

	"golang.org/x/sys/windows"
)

//go:embed page.js
var pageJSRaw string

var pageJS string

// Perfis: só um Stremio abre por vez. A porta diz qual (pc/porta-ligar.reg)
var profilePorts = []struct {
	name string
	port int
}{{"A", 9222}, {"B", 9223}}

type stremioConn struct {
	profile string
	email   string
	c       *cdp
}

var (
	stMu sync.Mutex
	cur  *stremioConn
)

func current() *stremioConn {
	stMu.Lock()
	defer stMu.Unlock()
	if cur != nil && !cur.c.alive() {
		cur = nil
	}
	return cur
}

var errClosed = errors.New("o Stremio está fechado no PC")

// Chama window.__strc.<fn>(args...) na página (injetando o page.js se precisar)
func (s *stremioConn) run(ctx context.Context, fn string, out any, args ...any) error {
	if args == nil {
		args = []any{}
	}
	a, _ := json.Marshal(args)
	expr := pageJS + "\n;window.__strc." + fn + "(..." + string(a) + ")"
	return s.c.eval(ctx, expr, out)
}

func callStremio(timeout time.Duration, fn string, out any, args ...any) error {
	s := current()
	if s == nil {
		return errClosed
	}
	ctx, cancel := context.WithTimeout(context.Background(), timeout)
	defer cancel()
	return s.run(ctx, fn, out, args...)
}

// Procura o Stremio aberto a cada 2 s e se liga a ele (e de novo quando for reaberto)
func watchStremio() {
	pageJS = strings.ReplaceAll(pageJSRaw, "__VERSION__", version)
	lastErr := ""
	note := func(e string) {
		if e != lastErr {
			lastErr = e
			logf("Stremio: %s", e)
		}
	}
	for {
		if current() == nil {
			for _, p := range profilePorts {
				ws, err := findPage(p.port)
				if err != nil {
					continue
				}
				c, err := dialCDP(ws)
				if err != nil {
					note("conexão com a porta falhou: " + err.Error())
					continue
				}
				s := &stremioConn{profile: p.name, c: c}
				ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
				var pr struct {
					Email string `json:"email"`
				}
				if err := s.run(ctx, "profile", &pr); err != nil {
					// A página ainda está carregando (window.core não existe): tenta de novo depois
					note("página ainda não pronta: " + err.Error())
					cancel()
					c.close()
					continue
				}
				cancel()
				// Canal da página para o programa: o botão de contas dentro do Stremio chama
				// window.__strcSend(json) e o pedido chega aqui (a função é recriada em pushAccButton)
				c.onBinding = func(name, payload string) {
					if name == "__strcSend" {
						handlePageReq(payload)
					}
				}
				bctx, bcancel := context.WithTimeout(context.Background(), 3*time.Second)
				if _, err := c.call(bctx, "Runtime.addBinding", map[string]any{"name": "__strcSend"}); err != nil {
					note("canal da página falhou: " + err.Error())
				}
				bcancel()
				s.email = pr.Email
				setEmail(p.name, pr.Email)
				stMu.Lock()
				cur = s
				stMu.Unlock()
				logf("Stremio conectado: perfil %s", p.name)
				updateTray()
				go pushState()
				go sendI18n(nil) // outro perfil pode ter outro idioma
				go func() {
					<-c.closed
					logf("Stremio desconectado: perfil %s", p.name)
					updateTray()
					pushState()
				}()
				break
			}
		}
		time.Sleep(2 * time.Second)
	}
}

// Abre um perfil do Stremio (pedido do celular). Devolve o aviso para o celular: uma chave de texto
// (traduzida lá, no idioma do Stremio) e o nome da conta
func openProfile(p string) (key, name string) {
	label := func(p string) string {
		if e := getConfig().Emails[p]; e != "" {
			return e
		}
		return "Stremio " + p
	}
	if s := current(); s != nil {
		if s.profile == p {
			return "alreadyOpen", label(p)
		}
		return "closeOtherFirst", label(s.profile)
	}
	exe := profileExe(p)
	if exe == "" {
		return "notConfigured", label(p)
	}
	if _, err := os.Stat(exe); err != nil {
		return "exeNotFound", label(p)
	}
	cmd := exec.Command(exe)
	cmd.Dir = dirOf(exe)
	if err := cmd.Start(); err != nil {
		return "openFailed", label(p)
	}
	go cmd.Wait()
	return "opening", label(p)
}

// O nome do .exe de cada perfil: é por ele que a porta de controle é ligada (pc/porta-ligar.reg)
var profileNames = map[string]string{"A": "stremio-shell-ng.exe", "B": "stremio-shell-ng-2.exe"}

// Fecha o Stremio aberto (pedido do celular). Pede a ele mesmo, que guarda onde o vídeo parou; se não
// fechar em alguns segundos, encerra o processo. Devolve false se ele continuou aberto.
func closeStremio() bool {
	s := current()
	if s == nil {
		return true
	}
	name := profileNames[s.profile]
	if err := callStremio(5*time.Second, "quit", nil); err != nil {
		logf("fechar o Stremio: %v", err)
	}
	if waitExit(name, 5*time.Second) {
		return true
	}
	logf("o Stremio não fechou sozinho: encerrando")
	cmd := exec.Command("taskkill", "/F", "/T", "/IM", name)
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	cmd.Run()
	return waitExit(name, 3*time.Second)
}

func waitExit(name string, timeout time.Duration) bool {
	for end := time.Now().Add(timeout); time.Now().Before(end); time.Sleep(200 * time.Millisecond) {
		if !running(name) {
			return true
		}
	}
	return false
}

func running(name string) bool {
	h, err := windows.CreateToolhelp32Snapshot(windows.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return true
	}
	defer windows.CloseHandle(h)
	e := windows.ProcessEntry32{Size: uint32(unsafe.Sizeof(windows.ProcessEntry32{}))}
	for err = windows.Process32First(h, &e); err == nil; err = windows.Process32Next(h, &e) {
		if strings.EqualFold(windows.UTF16ToString(e.ExeFile[:]), name) {
			return true
		}
	}
	return false
}

func dirOf(p string) string {
	i := strings.LastIndexAny(p, `\/`)
	if i < 0 {
		return "."
	}
	return p[:i]
}
