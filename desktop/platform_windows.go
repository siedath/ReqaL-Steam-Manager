package main

import (
	"encoding/json"
	"golang.org/x/sys/windows"
	"os"
	"os/exec"
	"path/filepath"
	"unsafe"
)

func protect(p []byte, encrypt bool) ([]byte, error) {
	if len(p) == 0 || len(p) > 65536 {
		return nil, malformed
	}
	in := windows.DataBlob{Size: uint32(len(p)), Data: &p[0]}
	var out windows.DataBlob
	var e error
	if encrypt {
		e = windows.CryptProtectData(&in, nil, nil, 0, nil, 1, &out)
	} else {
		e = windows.CryptUnprotectData(&in, nil, nil, 0, nil, 1, &out)
	}
	if e != nil {
		return nil, e
	}
	defer windows.LocalFree(windows.Handle(uintptr(unsafe.Pointer(out.Data))))
	b := unsafe.Slice(out.Data, out.Size)
	defer clear(b)
	return append([]byte(nil), b...), nil
}
func save(a login) error {
	data, _ := json.Marshal(a)
	defer clear(data)
	b, e := protect(data, true)
	if e != nil {
		return e
	}
	return store("session.bin", b)
}
func restore() (a login) {
	b, e := os.ReadFile(filepath.Join(dir, "session.bin"))
	if e == nil {
		p, e := protect(b, false)
		if e == nil {
			defer clear(p)
			if json.Unmarshal(p, &a) == nil && a.ID > 0 && a.User != "" {
				return a
			}
		}
	}
	return login{}
}
func launch(url string) error {
	for _, base := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles")} {
		if !filepath.IsAbs(base) {
			continue
		}
		path := filepath.Join(base, "Microsoft", "Edge", "Application", "msedge.exe")
		if exec.Command(path, "--app="+url, "--window-size=1160,790").Start() == nil {
			return nil
		}
	}
	return exec.Command(filepath.Join(os.Getenv("SystemRoot"), "explorer.exe"), url).Start()
}
func single() bool {
	name, _ := windows.UTF16PtrFromString("Local\\ReqaLDesktop1")
	_, err := windows.CreateMutex(nil, false, name)
	return err == nil
}
func notify(msg string) {
	title, _ := windows.UTF16PtrFromString("ReqaL Steam Manager")
	p, _ := windows.UTF16PtrFromString(msg)
	windows.MessageBox(0, p, title, 0)
}
