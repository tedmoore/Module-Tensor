GranHarm : MT_Module {
	const defaultNoteOptions = #[-8,-7,-5,-3,-2,0,2,4,6,7,9];
	var recBuf, loadedBuf, currentBuffer, privateGroup;

	*initClass {
		StartUp.defer {
			SynthDef(\cm_granHarm_rec,{
				arg inBus, buf;
				RecordBuf.ar(Mix(In.ar(inBus,ModuleTensor.numChannelsPerBus)),buf,loop:0,doneAction:2);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		recBuf = Buffer.alloc(target.server,target.server.sampleRate);
		privateGroup = Group(target);

		MT_OpenDialogButton(
			parent: this,
			identifier: \path,
			state: ["load file"],
			okFunc: {
				arg path;
				loadedBuf !? _.free;
				loadedBuf = Buffer.readChannel(target.server,path,channels:[0]);
				currentBuffer = loadedBuf;
			}
		);

		MT_NumberBox(
			parent: this,
			label: \numNotes,
			controlSpec: ControlSpec(1,6,step:1),
			action: nil,
			initVal: 3,
			initAction: false,
			synthParamTarget: SynthParamTarget()
		);

		this.addSlider(
			label: \dur,
			controlSpec: ControlSpec(10,30),
			action: nil,
			initVal: 18,
			initAction: false,
			synthParamTarget: SynthParamTarget()
		);

		MT_Button(
			parent: this,
			identifier: \record,
			state: ["record",Color.black,Color.red],
			action: {
				Synth(\cm_granHarm_rec,[\inBus,inBus_,\buf,recBuf],privateGroup);
				currentBuffer = recBuf;
			}
		);

		MT_Button(
			parent: this,
			identifier: \play,
			state: ["play",Color.black,Color.green],
			action: {
				var transps = defaultNoteOptions.size.collect{arg i; saveItems["noteOption%".format(i).asSymbol].value}.scramble[0..(saveItems[\numNotes].value-1).asInteger];

				currentBuffer !? (_.normalize);

				SynthDef(\cm_granHarm,{
					arg pauseGate = 1, gate = 1, buf;
					var sig,trig,rate,pan,trigRate,amp,bufDur;
					trigRate = EnvGen.kr(Env([4,60,0],[saveItems[\dur].value*0.5,saveItems[\dur].value*0.5],\sin));
					trig = Dust.kr(trigRate);
					rate = 2**(Demand.kr(trig,0,Dxrand(transps,inf))/12);
					pan = Demand.kr(trig,0,Drand([-0.75,-0.25,0.25,0.75],inf));
					amp = EnvGen.kr(Env([-60,0,-60,-130],[saveItems[\dur].value*0.5,saveItems[\dur].value*0.5,0.1],[\sin,\sin,\lin]),doneAction:2);
					bufDur = BufDur.kr(buf);
					sig = TGrains.ar(ModuleTensor.numChannelsPerBus,trig,buf,rate,bufDur*0.5,0.5,pan,amp.dbamp,4);
					sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
					sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
					// sig.poll;
					Out.ar(outBus_,sig);
				}).play(privateGroup,args:[\buf,currentBuffer]);
			}
		);

		this.addGui(
			StaticText().string_("Note Options Pool:").maxHeight_(20)
		);

		defaultNoteOptions.do{
			arg no, i;

			MT_NumberBox(
				parent: this,
				label: "noteOption%".format(i).asSymbol,
				controlSpec: ControlSpec(-24,24),
				action: {},
				initVal: no,
				initAction: false,
				synthParamTarget: SynthParamTarget()
			);
		};

		this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		win.close;

		privateGroup.set(\gate,0);

		AppClock.sched(0.03,{
			recBuf.free;
			loadedBuf.free;
			privateGroup.free;
			nil;
		});
	}

	run {
		arg bool;
		if(bool){ privateGroup.run(true) };
		privateGroup.set(\pauseGate,bool.asInteger);
	}
}
