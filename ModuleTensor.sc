ModuleTensor : StateSaver {

	classvar <colors,
	<volumeControlSpec,
	<numChannelsPerBus = 2,
	<numLayers = 4,
	<numCavitiesPerLayer = 25,
	<layerNames,
	modulesListWin;

	var <server,
	showRouting,
	routingwin,
	currentSavePath,
	recButton,
	recSynths,
	<currentLayer = 0,
	nnMapperManager;

	*initClass {

		volumeControlSpec = ControlSpec(-130.0,0.0,-3.0,0.1);

		colors = IdentityDictionary.new;

		colors[\orange] = Color.new255(246,83,0);

		colors[\layers] = [
			Color.new255(0,171,255),
			Color.new255(0,213,100),
			Color.new255(255,75,68),
			Color.new255(255,208,0)
		];

		colors[\tricolorToggles] = [
			Color.newHex("4CB749"), // green
			Color.newHex("D5AF4D"), // yellow
			Color.newHex("F36F18")  // orange
		];

		colors[\store] = Color.white;
		colors[\recall] = Color.fromHexString("3B4A61"); // dark blue

		layerNames = ["Blue","Green","Red","Yellow"];

		StartUp.defer{
			SynthDef(\MT_RecordBus,{
				arg recBuf, bus;
				DiskOut.ar(recBuf,In.ar(bus));
			}).add;
		}
	}

	save {
		var dict = super.save;
		dict[\currentLayer] = currentLayer;
		dict[\hidManager] = HIDManager.save;
		dict[\modulationManager] = ModulationManager.save;
		dict[\nnMapperManager] = nnMapperManager.save;
		^dict;
	}

	load {
		arg dict, mode;
		super.load(dict,mode);
		nnMapperManager.load(dict[\nnMapperManager]);
		ModulationManager.load(dict[\modulationManager], mode);
		HIDManager.load(dict[\hidManager], mode);
		this.setLayer(dict[\currentLayer] ? currentLayer);

		if(mode == StateSaver.systemLoad){
			AppClock.sched(0.1,{
				this.loadWinBounds(dict);
				nil;
			});
		};
	}

	*getLatestPath {
		arg path;
		^PathName(path.dirname).files.last.fullPath;
	}

	*new {
		arg server, input, output, action, nOutChannels = 18, loadPath, force57120 = true, checkForLatestPath = true;

		if(loadPath.isNil || checkForLatestPath.not){
			^super.new.init(
				server_: server,
				input: input,
				output: output,
				action: action,
				nOutChannels: nOutChannels,
				loadPath: loadPath,
				force57120: force57120
			);
		}{
			var realPath = loadPath;

			if(PathName(realPath).isAbsolutePath.not){ realPath = File.realpath(ModuleTensor.class.filenameSymbol).dirname+/+"saves"+/+loadPath };

			if(File.exists(realPath)){
				var latestPath;

				latestPath = this.getLatestPath(realPath);

				if(realPath == latestPath){
					^super.new.init(
						server_: server,
						input: input,
						output: output,
						action: action,
						nOutChannels: nOutChannels,
						loadPath: realPath,
						force57120: force57120
					);
				}{
					var w = Window.centered("File Path Check",400,100);
					w.layout = VLayout(
						StaticText()
						.string_("% is not the latest save.\nWhich should be loaded?".format(loadPath))
						.align_(\center),
						HLayout(
							Button().states_([[PathName(loadPath).fileNameWithoutExtension]]).action_({
								w.close;
								ModuleTensor(
									server: server,
									input: input,
									output: output,
									action: action,
									nOutChannels: nOutChannels,
									loadPath: realPath,
									force57120: force57120,
									checkForLatestPath: false
								);
							}),
							Button().states_([[PathName(latestPath).fileNameWithoutExtension]]).action_({
								w.close;
								ModuleTensor(
									server: server,
									input: input,
									output: output,
									action: action,
									nOutChannels: nOutChannels,
									loadPath: latestPath,
									force57120: force57120,
									checkForLatestPath: false
								);
							})
						)
					);
					w.front;
				};
			}{
				Error("% loadPath does not exist: %".format(thisMethod,realPath)).throw;
			}
		}
	}

	init {
		arg server_, input, output, action, nOutChannels, loadPath, force57120 = true;

		if(force57120 && (NetAddr.localAddr.port != 57120)){
			"% NetAddr.localAddr.port != 57120, (it is %) please restart SuperCollider!".format(thisMethod,NetAddr.localAddr.port).throw;
		};

		server = server_;

		server.options.inDevice_(input);
		server.options.outDevice_(output ? input);
		server.options.memSize_(4096*32);
		server.options.numInputBusChannels_(8);
		server.options.numOutputBusChannels_(nOutChannels);
		server.options.numAudioBusChannels_(3200);
		server.options.numControlBusChannels_(16384 * 2);
		server.options.maxNodes_(2048);
		server.options.numWireBufs_(512);

		server.waitForBoot{

			identifier = 'mt';
			recSynths = List.new;
			currentSavePath = loadPath;

			Font.setDefault(Font("Helvetica",12));
			MIDIIn.connectAll;

			HIDManager(this);
			ModulationManager(this);
			nnMapperManager = NN_Mapper_Manager(this).visible_(false);

			win = Window("ModuleTensor");

			MT_InputLevelSliders(server,\addToHead,this);
			MT_CavityManager(saveItems[\inputLevelSliders].group,\addAfter,this);
			MT_InputBusAssign(saveItems[\cavityManager].group,addAction:\addAfter,parent:this,identifier:\outputBusFunnel);
			MT_OutputLevelSliders(
				parent:this,
				identifier:\outputLevelSliders,
				target:saveItems[\outputBusFunnel].synth,
				addAction:\addAfter,
				inbus:saveItems[\outputBusFunnel].outbus
			);

			MT_Slider(
				parent: this,
				label:"MasterVol",
				controlSpec:ModuleTensor.volumeControlSpec,
				action:{
					arg sl;
					saveItems[\outputLevelSliders].cb.setAt(2,sl.value);
				},
				initVal:-130,
				initAction:true,
				layout:'vert',
				synthParamTarget:SynthParamTarget(
					bus: saveItems[\outputLevelSliders].cb.subBus(2),
					synth: saveItems[\outputLevelSliders].synth
				)
			).isStateLoadable_(false).isSystemLoadable_(false);

			MT_Toggle(
				parent: this,
				identifier: \masterToggle,
				states:[
					["🔇",Color.black,Color.red],
					["🔊",Color.black,Color.green]
				],
				action:{
					arg b;
					saveItems[\outputLevelSliders].cb.setAt(3,b.value)
				},
				synthParamTarget:SynthParamTarget(
					bus: saveItems[\outputLevelSliders].cb.subBus(3),
					synth: saveItems[\outputLevelSliders].synth
				),
				initState:1,
				initAction:true
			).isStateLoadable_(false).isSystemLoadable_(false);

			win.layout = VLayout(
				this.topRowButtons,
				HLayout(
					saveItems[\cavityManager].view,
					VLayout(
						saveItems[\MasterVol],
						saveItems[\MasterVol].createAssignmentButton,
						saveItems[\masterToggle],
						saveItems[\masterToggle].createAssignmentButton
					)
				),
				this.bottomRowButtons;
			);

			win.layout.spacing = 0;
			win.layout.margins = 0;

			win.center;
			win.front;

			if(loadPath.notNil){ this.load(Object.readArchive(loadPath),StateSaver.systemLoad) };

			OSCFunc({
				arg msg;
				this.setLayer(msg[1].asInteger);
			},"/switchLayer");

			action.(this);
		};
	}

	cavityManager {
		^saveItems[\cavityManager];
	}

	topRowButtons {
		var layout = HLayout();

		layout.add(StaticText().string_("Inputs:").minHeight_(16));

		MT_InputLevelSliders.nInputs.do{
			arg index, i;
			var id = "/mt/input%".format(i).asSymbol;

			MT_InputBusAssign.registerBus(
				bus:saveItems[\inputLevelSliders].outbus.subBus(
					offset:i*ModuleTensor.numChannelsPerBus,
					numChannels:ModuleTensor.numChannelsPerBus
				),
				identifier:id,
				nameString:"Input: %".format(i)
			);

			layout.add(
				DragSource()
				.align_(\center)
				.object_(id)
				.string_(i)
				.dragLabel_("In: "++i)
				.minHeight_(16)
			)
		};

		// save as state to disk
		layout.add(
			Button()
			.states_([["Save As",Color.black,Color.white]])
			.action_({this.saveAs})
			.minHeight_(16)
		);

		// save++ state to disk by incrementing the name
		layout.add(
			Button()
			.states_([["Save++",Color.black,Color.white]])
			.action_({this.saveIncrement})
			.minHeight_(16)
		);

		// save state to disk
		layout.add(
			Button()
			.states_([["Save",Color.black,Color.white]])
			.action_({
				if(currentSavePath.notNil){
					this.save.writeArchive(currentSavePath);
					this.postSuccessfulSave;
				}{
					this.saveAs;
				}
			})
			.minHeight_(16)
			.resizeToHint
		);

		// recording
		layout.add(
			recButton = Button()
			.states_([["Record",Color.black,Color.green],["Stop Rec",Color.black,Color.red]])
			.action_({
				arg b;
				if(b.value.asBoolean){
					this.startRecording;
				}{
					this.stopRecording;
				}
			})
			.minHeight_(16)
		);

		layout.add(
			Button()
			.states_([["Rec Warning"]])
			.action_({this.showRecWarning})
			.minHeight_(16)
		);

		layout.add(
			Button()
			.states_([["Routing"],["Hide Rout"]])
			.action_({
				arg but;
				showRouting = but.value.asBoolean;

				// TODO: re-enable routing view
				// routingView.refresh;
			})
			.minHeight_(16)
		);

		layout.add(
			Button()
			.states_([["Auto Layout"]])
			.action_({saveItems[\cavityManager].autoLayoutModuleWindows})
			.minHeight_(16);
		);

		layout.margins = 0;
		layout.spacing = 0;

		^layout;
	}

	bottomRowButtons {
		var layout = HLayout();

		// jump to a layer
		ModuleTensor.numLayers.do{
			arg i;
			var c = ModuleTensor.colors[\layers][i];
			var addr = "goToLayer%".format(i).asSymbol;

			MT_Button(
				parent: this,
				identifier: addr,
				state:["",c,c],
				action:{
					this.setLayer(i);
				}
			).minWidth_(40);

			layout.add(saveItems[addr]);
			layout.add(saveItems[addr].createAssignmentButton.maxWidth_(16));
		};

		layout.add(StaticText().string_("Output:"));
		layout.add(saveItems[\outputBusFunnel].view);

		// show modules
		layout.add(
			Button().states_([["Modules List"]]).action_{
				if(modulesListWin.isNil){
					this.listModules;
				}{
					if(modulesListWin.isClosed){
						this.listModules;
					}{
						modulesListWin.front;
					}
				}
			}
		);

		// show key modes
		layout.add(
			Button().states_([["Key Modes"]]).action_{
				HIDManager.editKeyModes;
			}
		);

		// show input volumes
		layout.add(
			Button().states_([
				["Input Levels",Color.black,Color.new255(226,266,266)],
				["Input Levels",Color.black,Color.gray]
			]).action_{
				arg b;
				saveItems[\inputLevelSliders].visible(b.value);
			}
		);

		// show output volumes
		layout.add(
			Button().states_([
				["Output Levels",Color.black,Color.new255(226,266,266)],
				["Output Levels",Color.black,Color.gray]
			]).action_{
				arg b;
				saveItems[\outputLevelSliders].visible(b.value);
			}
		);

		// server nn mapper manager
		layout.add(
			Button().states_([
				["NN Mapper",Color.black,Color.new255(226,266,266)],
				["NN Mapper",Color.black,Color.gray]
			]).action_{arg b; nnMapperManager.visible_(b.value.asBoolean) };
		);

		// TODO:
		// lang nn mapper manager

		// TODO:
		// show modulation bay

		// TODO:
		// hide extraneous windows

		^layout;
	}

	listModules {
		arg rect;
		var labelWidth = 100, labelHeight = 16;

		modulesListWin = Window.centered("Modules",300,800);

		modulesListWin.view.decorator_(FlowLayout(Rect(
			0,
			0,
			modulesListWin.bounds.width,
			modulesListWin.bounds.height),
		0@0,0@0));

		MT_Module.subclasses.asList.sort({arg a, b; a.name < b.name}).do{
			arg c;
			DragSource(modulesListWin,Rect(0,0,labelWidth,labelHeight))
			.align_(\center)
			.object_(c)
			.string_(c.name)
			.dragLabel_(c.name.asString);
		};

		modulesListWin.shrinkToDecorator;
		modulesListWin.center;
		modulesListWin.front;
	}

	showRecWarning {
		var recWarnWin = Window("Recording Warning",Rect(50,50,1200,800));
		var halfWidth = recWarnWin.bounds.width/2;
		var textHeight = 120;

		StaticText(recWarnWin,Rect(0,0,recWarnWin.bounds.width,textHeight))
		.align_(\center)
		.font_(Font("Helvetica",60))
		.string_("RECORDING WARNING:\nwould you like to start recording?");

		Button(recWarnWin,Rect(0,textHeight,halfWidth,recWarnWin.bounds.height-textHeight))
		.font_(Font("Helvetica",120))
		.states_([["Yes",Color.black,Color.green]])
		.action_({
			recButton.valueAction_(1);
			recWarnWin.close;
		});

		Button(recWarnWin,Rect(halfWidth,textHeight,halfWidth,recWarnWin.bounds.height-textHeight))
		.font_(Font("Helvetica",120))
		.states_([["No",Color.black,Color.red]])
		.action_({
			recWarnWin.close;
		});
		recWarnWin.front;
	}

	setLayer {
		arg layer;
		currentLayer = layer;
		saveItems[\cavityManager].setLayer(currentLayer);
		HIDManager.setLayer(currentLayer);
		ModulationManager.reflow(currentLayer);
	}

	fixSavePath {
		arg savePath;
		if(savePath[savePath.size-5..savePath.size-1] != ".sccm",{
			savePath = savePath++".sccm";
		});
		^savePath;
	}

	postSuccessfulSave {
		"CM Saved: %\n\t%".format(PathName(currentSavePath).fileName,currentSavePath).postln;
	}

	saveAs {
		var goToFolder = PathName(File.realpath(ModuleTensor.class.filenameSymbol).dirname).fullPath +/+ "saves";

		if(currentSavePath.notNil){
			goToFolder = currentSavePath.dirname;
		};

		Dialog.savePanel({
			arg path;
			path = this.fixSavePath(path);
			currentSavePath = path;
			this.save.writeArchive(currentSavePath);
			this.postSuccessfulSave;
		},{
			"save cancelled!".postln;
		},File.realpath(ModuleTensor.class.filenameSymbol).dirname+/+"saves/");
	}

	saveIncrement {
		if(currentSavePath.isNil,{
			this.saveAs;
		},{
			currentSavePath = this.nextName(currentSavePath);
			this.save.writeArchive(currentSavePath);
			this.postSuccessfulSave;
		});
	}

	nextName {
		arg path;
		var pn = PathName(path);
		var stem = pn.fileNameWithoutExtension;
		var next = PathName(stem).nextName;
		^(pn.pathOnly+/+"%.sccm".format(next));
	}

	// RECORDING

	startRecording {

		/*
		TODO: record pairs of output channels to stereo files so that when i record output channels
		0 and 1 i don't have to interleave them later.
		*/

		var recInputs = saveItems[\inputLevelSliders].recordToggles.collect{arg t; t.value == 1};
		var recOutputs = saveItems[\outputLevelSliders].recordToggles.collect{arg t; t.value == 1};

		if(recInputs.includes(true) || recOutputs.includes(true)){
			var dir, dateTime;

			dateTime = Date.localtime.stamp;
			dir = "%/improvPatch/improvPatch_%/".format(Platform.recordingsDir,dateTime);
			File.mkdir(dir);

			recInputs.do{
				arg boolean, i;
				if(boolean){
					var b, sy;

					b = Buffer.alloc(
						server: server,
						numFrames: 65536*pow(2,rrand(1,3)),
						numChannels: 1
					).write(
						path: dir+/+"improvPatch_in_"++i++"_"++dateTime++".wav",
						headerFormat: "wav",
						sampleFormat: "int24",
						numFrames: 0,
						startFrame: 0,
						leaveOpen: true
					);

					sy = Synth(
						defname:\MT_RecordBus,
						args:[\recBuf,b,\bus,saveItems[\inputLevelSliders].synth.outbus.subBus(i)],
						target:saveItems[\inputLevelSliders].synth,
						addAction:\addAfter
					);

					recSynths.add((sy:sy,buffer:b));
				};
			};

			recOutputs.do{
				arg boolean, i;
				if(boolean){
					var b, sy;

					b = Buffer.alloc(
						server: server,
						numFrames: 65536*pow(2,rrand(1,3)),
						numChannels: 1
					).write(
						path: dir+/+"improvPatch_out_"++i++"_"++dateTime++".wav",
						headerFormat: "wav",
						sampleFormat: "int24",
						numFrames: 0,
						startFrame: 0,
						leaveOpen: true
					);

					sy = Synth(
						defName: \MT_RecordBus,
						args: [\recBuf,b,\bus,i],
						target: saveItems[\outputLevelSliders].synth,
						addAction: \addAfter
					);

					recSynths.add((sy:sy,buffer:b))
				};
			};
		}{
			"---NO TRACKS RECORD ENABLED".warn;
			recButton.value_(0);
		};
	}

	stopRecording {
		recSynths.do{
			arg ev;
			ev.sy.free;
			ev.buffer.close;
			ev.buffer.free;
		};
		recSynths = List.new;
	}
}