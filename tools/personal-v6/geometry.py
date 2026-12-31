from pathlib import Path
def change(file,old,new):
 src=Path("smali")/file
 body=src.read_text()
 assert body.count(old)==1
 src.write_text(body.replace(old,new))
change('smali_classes13/app/lawnchair/hotseat/HotseatPagedView.smali','''    iget-boolean v6, p0, Lapp/lawnchair/hotseat/HotseatPagedView;->isPagingEnabled:Z

    if-eqz v6, :cond_3

    if-eqz p2, :cond_3''','''    if-eqz p2, :cond_3''')
change('smali_classes7/com/android/launcher3/DeviceProfile.smali','''    .line 2036
    iget-boolean v0, p0, Lcom/android/launcher3/DeviceProfile;->isTaskbarPresent:Z

    if-nez v0, :cond_0''','''    .line 2036
    iget-object v0, p0, Lcom/android/launcher3/DeviceProfile;->mDeviceProperties:Lcom/android/launcher3/deviceprofile/DeviceProperties;

    invoke-virtual {v0}, Lcom/android/launcher3/deviceprofile/DeviceProperties;->isPhone()Z

    move-result v0

    if-nez v0, :check_panels

    iget-boolean v0, p0, Lcom/android/launcher3/DeviceProfile;->isTaskbarPresent:Z

    if-nez v0, :cond_0

    :check_panels''')
