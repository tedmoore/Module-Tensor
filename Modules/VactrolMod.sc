VactrolMod : MT_Module {
	classvar update_freq = 40;
	var synth, serialPort, task;

	*initClass {
		StartUp.defer{
			SynthDef(\MT_Vactrol_Input,{
				arg inBus, outBus, gate = 1, pauseGate = 1;
				var sig = In.ar(inBus,ModuleTensor.numChannelsPerBus);
				sig = LeakDC.ar(sig);
				sig = HPF.ar(sig,40);
				sig = HPF.ar(sig,40);
				sig = HPF.ar(sig,40);
				sig = HPF.ar(sig,40);
				sig = HPF.ar(sig,40);
				sig = sig * PauseFreeGate(gate,pauseGate);
				Out.ar(outBus,sig);
			}).add;
		}
	}

	init {
		arg inBus_, outBus_, target, parent_, action;
		var vals;

		this.connectWithParent(parent_);

		synth = Synth(\MT_Vactrol_Input,[\inBus,inBus_,\outBus,outBus_],target);

		SerialPort.closeAll;

		MT_PopUpMenu(
			parent: this,
			identifier: \serialPort,
			items: ["None"] ++ SerialPort.devices,
			action: {
				arg pum;
				if(pum.value > 0){
					serialPort !? (_.close);
					serialPort = SerialPort(pum.item,230400);
				}{
					serialPort !? (_.close);
				};
			}
		)
		.isStateLoadable_(false);

		vals = 0.dup(6);

		6.do{
			arg i;
			MT_Slider(
				parent: this,
				label: "vactrol%".format(i).asSymbol,
				controlSpec: nil.asSpec,
				action: {
					arg sl;
					vals[i] = sl.value;
				},
				initVal: 0,
				initAction: true,
				synthParamTarget: SynthParamTarget(),
			);
		};

		task = Task{
			loop{
				var sendstring = "";
				vals.do({
					arg val;
					sendstring = sendstring ++ (val*255).asInteger.asString.padLeft(3,"0");
				});
				sendstring = sendstring ++ "\n";
				serialPort !? (_.putAll(sendstring));
				update_freq.reciprocal.wait;
			};
		}.play;

		this.finishGUI;

		action.(this);
	}

	free {
		synth.set(\gate,0);
		serialPort !? (_.close);
		task.stop;
		win.close;
		this.removeAssignmentsFromHIDManager;
	}


	run {
		arg bool;
		if(bool){
			synth.run(true);
			task.play;
		}{
			task.pause;
		};
		synth.set(\pauseGate,bool.asInteger);
	}
}