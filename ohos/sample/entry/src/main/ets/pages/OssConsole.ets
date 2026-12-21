import { picker } from '@kit.CoreFileKit'
import { common } from '@kit.AbilityKit'
import { fileIo as fs } from '@kit.CoreFileKit'
import { BusinessError } from '@kit.BasicServicesKit'
import { invoke } from 'libentry.so'

function fileNameOf(uri: string): string {
  const path = uri.split('?')[0]
  const slash = path.lastIndexOf('/')
  const raw = slash >= 0 ? path.substring(slash + 1) : path
  return decodeURIComponent(raw)
}

/** ArkUI console for the Kotlin OSS shared library. Credentials stay in this page. */
@Component
export struct OssConsole {
  @State accessKeyId: string = ''
  @State accessKeySecret: string = ''
  @State securityToken: string = ''
  @State region: string = 'cn-hangzhou'
  @State endpoint: string = ''
  @State bucketName: string = ''
  @State objectKey: string = 'sample/hello.txt'
  @State prefix: string = 'sample/'
  @State bodyText: string = 'hello from the OSS Kotlin SDK'
  @State selectedUri: string = ''
  @State selectedName: string = ''
  @State showProgress: boolean = false
  @State uploadPercent: number = 0
  @State downloadPath: string = ''
  @State partSizeText: string = ''
  @State concurrencyText: string = '1'
  @State downloadPercent: number = 0
  @State output: string = ''

  build() {
    Scroll() {
      Column({ space: 12 }) {
        Text('填 STS 临时凭据。不要把长期 AccessKey 写进应用。')
          .fontSize(13)
          .fontColor('#666666')
          .width('100%')

        this.field('AccessKey ID', this.accessKeyId, (value: string) => { this.accessKeyId = value }, true)
        this.field('AccessKey Secret', this.accessKeySecret, (value: string) => { this.accessKeySecret = value }, true)
        this.field('Security Token', this.securityToken, (value: string) => { this.securityToken = value }, true)
        this.field('Region', this.region, (value: string) => { this.region = value }, false)
        this.field('Endpoint（可空）', this.endpoint, (value: string) => { this.endpoint = value }, false)
        this.field('Bucket', this.bucketName, (value: string) => { this.bucketName = value }, false)

        Text('Bucket').fontSize(16).width('100%')
        Flex({ wrap: FlexWrap.Wrap }) {
          Button('PutBucket').onClick(() => { this.putBucket() })
          Button('DeleteBucket').onClick(() => { this.deleteBucket() })
          Button('ListObjects').onClick(() => { this.listObjects() })
        }.width('100%')

        Text('Object').fontSize(16).width('100%')
        this.field('Object key', this.objectKey, (value: string) => { this.objectKey = value }, false)
        this.field('前缀', this.prefix, (value: string) => { this.prefix = value }, false)
        TextArea({ text: this.bodyText, placeholder: '上传内容' })
          .height(80)
          .width('100%')
          .onChange((value: string) => { this.bodyText = value })
        Button('选择本地文件').onClick(() => { this.pickFile() })
        Text(this.selectedName.length > 0 ? '已选文件: ' + this.selectedName : '未选文件时上传文本框内容')
          .fontSize(12)
          .fontColor('#666666')
          .width('100%')
        Row({ space: 8 }) {
          Checkbox()
            .select(this.showProgress)
            .onChange((value: boolean) => { this.showProgress = value })
          Text('显示上传进度').fontSize(13)
        }.width('100%')
        if (this.showProgress) {
          Progress({ value: this.uploadPercent, total: 100, type: ProgressType.Linear })
            .width('100%')
            .height(12)
            .color('#0A59F7')
        }
        Flex({ wrap: FlexWrap.Wrap }) {
          Button('PutObject').onClick(() => { this.putObject() })
          Button('HeadObject').onClick(() => { this.headObject() })
          Button('DeleteObject').onClick(() => { this.deleteObject() })
        }.width('100%')

        Text('下载').fontSize(16).width('100%')
        this.field('下载路径（空则写到缓存目录）', this.downloadPath, (value: string) => { this.downloadPath = value }, false)
        this.field('分片大小（字节，空为对象的 1/10）', this.partSizeText, (value: string) => { this.partSizeText = value }, false)
        this.field('并发数（1 为顺序）', this.concurrencyText, (value: string) => { this.concurrencyText = value }, false)
        Progress({ value: this.downloadPercent, total: 100, type: ProgressType.Linear })
          .width('100%')
          .height(12)
          .color('#0A59F7')
        Flex({ wrap: FlexWrap.Wrap }) {
          Button('下载到内存').onClick(() => { this.getObject() })
          Button('下载到文件').onClick(() => { this.getObjectToFile() })
          Button('分片下载').onClick(() => { this.downloadInParts() })
        }.width('100%')

        Text('Presign').fontSize(16).width('100%')
        Flex({ wrap: FlexWrap.Wrap }) {
          Button('Put URL').onClick(() => { this.presign('PresignPut') })
          Button('Get URL').onClick(() => { this.presign('PresignGet') })
          Button('Head URL').onClick(() => { this.presign('PresignHead') })
        }.width('100%')

        Text(this.output.length > 0 ? this.output : '结果出现在这里')
          .fontSize(13)
          .fontColor('#222222')
          .width('100%')
      }
      .padding(16)
      .width('100%')
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#FFFFFF')
  }

  @Builder
  field(label: string, value: string, onChange: (value: string) => void, secret: boolean) {
    Column({ space: 4 }) {
      Text(label).fontSize(12).fontColor('#888888').width('100%')
      TextInput({ text: value, placeholder: label })
        .type(secret ? InputType.Password : InputType.Normal)
        .height(40)
        .width('100%')
        .onChange(onChange)
    }.width('100%')
  }

  private call(op: string, filePath: string): string {
    return invoke(
      op,
      this.region,
      this.endpoint,
      this.bucketName,
      this.objectKey,
      this.accessKeyId,
      this.accessKeySecret,
      this.securityToken,
      this.bodyText,
      this.prefix,
      filePath,
      this.partSizeText,
      this.concurrencyText
    )
  }

  private putBucket(): void {
    this.output = this.call('PutBucket', '')
  }

  private deleteBucket(): void {
    this.output = this.call('DeleteBucket', '')
  }

  private listObjects(): void {
    this.output = this.call('ListObjects', '')
  }

  private pickFile(): void {
    const documentPicker = new picker.DocumentViewPicker()
    const selectOptions = new picker.DocumentSelectOptions()
    selectOptions.maxSelectNumber = 1
    documentPicker.select(selectOptions).then((uris: Array<string>) => {
      if (uris.length === 0) {
        return
      }
      const uri = uris[0]
      const name = fileNameOf(uri)
      this.selectedUri = uri
      this.selectedName = name
      const prefix = this.prefix.length > 0 && !this.prefix.endsWith('/') ? this.prefix + '/' : this.prefix
      this.objectKey = prefix + name
    }).catch((error: BusinessError) => {
      if (error.code === 1001) {
        return
      }
      this.output = '选择文件失败\n' + error.code + ' ' + error.message
    })
  }

  private putObject(): void {
    this.uploadPercent = 0
    let filePath = ''
    if (this.selectedUri.length > 0) {
      filePath = this.cacheFile(this.selectedName.length > 0 ? this.selectedName : 'upload.bin')
      fs.copyFileSync(this.selectedUri, filePath)
    }
    this.output = this.call('PutObject', filePath)
    if (this.showProgress) {
      this.uploadPercent = 100
    }
  }

  private getObject(): void {
    this.output = this.call('GetObject', '')
  }

  private getObjectToFile(): void {
    this.downloadPercent = 0
    const path = this.downloadTarget(this.objectKey)
    this.output = this.call('GetObjectToFile', path)
    this.downloadPercent = 100
  }

  private downloadInParts(): void {
    this.downloadPercent = 0
    const path = this.downloadTarget(this.objectKey)
    this.output = this.call('DownloadParts', path)
    this.downloadPercent = 100
  }

  private headObject(): void {
    this.output = this.call('HeadObject', '')
  }

  private deleteObject(): void {
    this.output = this.call('DeleteObject', '')
  }

  private presign(op: string): void {
    this.output = this.call(op, '')
  }

  private downloadTarget(key: string): string {
    if (this.downloadPath.length > 0) {
      return this.downloadPath
    }
    const slash = key.lastIndexOf('/')
    const name = slash >= 0 ? key.substring(slash + 1) : key
    const fileName = name.length > 0 ? name : 'object.bin'
    return this.cacheFile(fileName)
  }

  private cacheFile(name: string): string {
    const context = this.getUIContext().getHostContext() as common.UIAbilityContext
    return context.cacheDir + '/' + name
  }
}
