using KabootarKonect.VpnService;

var builder = Host.CreateApplicationBuilder(args);
builder.Services.AddWindowsService(options =>
{
    options.ServiceName = "Kabootar Konect Virtual LAN Service";
});
builder.Services.AddHostedService<KabootarTunnelWorker>();

var host = builder.Build();
host.Run();
