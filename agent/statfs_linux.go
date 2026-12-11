//go:build linux

package main

import "syscall"

// storageKB возвращает объём и свободное место файловой системы в килобайтах.
// Используется для раздела /opt (Entware), поэтому путь приходит снаружи.
func storageKB(path string) (total, avail int64) {
	var st syscall.Statfs_t
	if err := syscall.Statfs(path, &st); err != nil {
		return 0, 0
	}
	bsize := int64(st.Bsize)
	return int64(st.Blocks) * bsize / 1024, int64(st.Bavail) * bsize / 1024
}
